/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.file.audio.ffmpeg;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioMetadata;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.infrastructure.process.CommandRunner;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessFailure;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessRunner;

/**
 * Renders audio renditions by running ffprobe and ffmpeg as separate processes.
 *
 * <p>
 * <strong>Why a process.</strong> A media decoder is the part of a server most exposed to hostile input.
 * Run as its own process, a decoder that crashes or is tricked takes down one conversion, not the server, and
 * it is killed outright when it outlives {@link FfmpegAudioOptions#timeout()}. The command lines and what
 * fences them are described by {@code FfmpegAudioCommands}.
 * </p>
 *
 * <p>
 * Each call writes the upload to a private working directory under a fixed name, asks ffprobe what the first
 * audio stream is (a file without one is not audio), refuses an input longer than
 * {@link FfmpegAudioOptions#maxDuration()}, runs ffmpeg once to write every rendition, checks each one is
 * smaller than {@link FfmpegAudioOptions#maxOutputBytes()} and probes as AAC no longer than the bound, hands them back
 * as files for the framework to stream to the store, and removes the directory once the last of
 * them is released.
 * </p>
 *
 * <p>
 * <strong>Failures</strong> are typed for the job queue. Bytes that are not audio are refused with
 * {@link UnsupportedFileTypeException}; a file too long, a rendition too large, or one the encoder rejects is an
 * {@link AudioRefusedException}; a timeout, a missing executable or an interrupt is an
 * {@link AudioUnavailableException}. Messages carry a sanitised tail of ffmpeg's diagnostics — the working
 * directory removed, control characters stripped, length bounded — and never a command line.
 * </p>
 *
 * {@snippet :
 *
 * AudioRenditionPort renderer = new FfmpegAudioRenditions(FfmpegAudioOptions.defaults());
 *
 * List<DerivedFile> streams = renderer.render(upload, AudioRenditionSpec.of(TrackStreams.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    FfmpegAudioOptions
 * @since  0.9.0
 */
public final class FfmpegAudioRenditions implements AudioRenditionPort {

    /** The media types named when an upload is refused as not audio. */
    private static final List<String> ACCEPTED_TYPES = List.of("audio/*");

    /** Opens a sentence about one rendition. */
    private static final String RENDITION = "The rendition ";

    /** The codec name ffprobe reports for AAC. */
    private static final String AAC = "aac";

    /** What the refusal of a non-audio upload says it found. */
    private static final String NO_AUDIO = "the bytes hold no audio stream";

    /** How much of ffmpeg's diagnostics a failure message carries. */
    private static final int DIAGNOSTIC_TAIL = 300;

    /** Reports a working directory that could not be removed, and the diagnostics of a failed encode. */
    private static final Logger LOGGER = LoggerFactory.getLogger(FfmpegAudioRenditions.class);

    /** Which ffmpeg runs, and under which limits. */
    private final FfmpegAudioOptions options;

    /** Runs ffmpeg, under {@link FfmpegAudioOptions#timeout()}. */
    private final CommandRunner encoder;

    /** Runs ffprobe, under {@link FfmpegAudioOptions#probeTimeout()}. */
    private final CommandRunner prober;

    /**
     * Creates the renderer.
     *
     * @param options which ffmpeg runs, and under which limits.
     */
    public FfmpegAudioRenditions(final FfmpegAudioOptions options) {

        this(options, new ProcessRunner(options.timeout()), new ProcessRunner(options.probeTimeout()));
    }

    /**
     * Creates the renderer over the given runners, so the command lines can be tested without a program.
     *
     * @param options which ffmpeg runs, and under which limits.
     * @param encoder runs the encoding command.
     * @param prober  runs the inspections.
     */
    FfmpegAudioRenditions(final FfmpegAudioOptions options, final CommandRunner encoder, final CommandRunner prober) {

        this.options = options;
        this.encoder = encoder;
        this.prober = prober;
    }

    @Override
    public List<DerivedFile> render(final UploadedFile source, final AudioRenditionSpec spec) {

        final AudioWorkspace workspace = AudioWorkspace.create();
        final Path work = workspace.path();
        boolean handedOver = false;

        try {

            final Path input = work.resolve(FfmpegAudioCommands.SOURCE);
            copy(source, input);
            final AudioProbe probed = inspect(source, input, work);

            if (probed.durationKnown() && probed.durationSeconds() > options.maxDuration().toSeconds()) {

                throw new AudioRefusedException(AudioRefusedException.Reason.TOO_LONG,
                    "The audio plays for "
                        + Math.round(probed.durationSeconds())
                        + " s; at most "
                        + options.maxDuration().toSeconds()
                        + " s are encoded.");
            }
            final List<Path> outputs = outputs(work, spec);
            encode(spec, probed, input, outputs, work);

            final List<DerivedFile> rendered = collect(spec, outputs, workspace, probed);
            handedOver = true;

            return rendered;
        } finally {

            // The renditions are files in the working directory: once they are returned it is theirs, and goes
            // with the last of them to be released. Until then, any way out of this method removes it.
            if (!handedOver) {

                workspace.remove();
            }
        }
    }

    private AudioProbe inspect(final UploadedFile source, final Path file, final Path work) {

        final ProcessResult result = run(prober, FfmpegAudioCommands.probe(options, file), work);

        if (result.succeeded()) {

            final Optional<AudioProbe> probed = AudioProbe.parse(result.output());

            if (probed.isPresent()) {

                return probed.get();
            }
        }

        throw new UnsupportedFileTypeException(source.contentType(), ACCEPTED_TYPES, NO_AUDIO,
            new ProcessFailure(ProcessFailure.Reason.REFUSED,
                "The upload holds no audio stream ffprobe can read: " + sanitised(result, work)));
    }

    private void encode(
        final AudioRenditionSpec spec, final AudioProbe probed, final Path input, final List<Path> outputs,
        final Path work) {

        final List<String> command = FfmpegAudioCommands.transcode(options, spec, probed, input, outputs);
        final ProcessResult result = run(encoder, command, work);

        if (!result.succeeded()) {

            final String reason = sanitised(result, work);

            if (LOGGER.isWarnEnabled()) {

                LOGGER.warn("ffmpeg exited with status {} converting audio: {}", result.exitStatus(), reason);
            }

            throw new AudioRefusedException(AudioRefusedException.Reason.ENCODING_FAILED,
                "ffmpeg could not encode the audio (exit status " + result.exitStatus() + "): " + reason);
        }
    }

    private List<DerivedFile> collect(
        final AudioRenditionSpec spec, final List<Path> outputs, final AudioWorkspace workspace,
        final AudioProbe source) {

        final List<DerivedFile> rendered = new ArrayList<>(outputs.size());
        final DerivedFile.Release release = workspace.sharedBy(outputs.size());
        final Path work = workspace.path();

        for (int index = 0; index < outputs.size(); index++) {

            final AudioRenditionSpec.Rendition rendition = spec.renditions().get(index);
            final Path output = outputs.get(index);
            final AudioProbe encoded = verify(rendition, output, work);

            rendered.add(DerivedFile.ofFile(rendition.variant(), rendition.container().contentType(), output,
                metadata(source, encoded), release));
        }

        return Collections.unmodifiableList(rendered);
    }

    // The duration is the source's when it says how long it plays, otherwise the rendition's; the rest describes the
    // rendition itself.
    private static Map<String, String> metadata(final AudioProbe source, final AudioProbe rendition) {

        final Map<String, String> facts = new LinkedHashMap<>();
        double seconds = rendition.durationSeconds();

        if (source.durationKnown()) {

            seconds = source.durationSeconds();
        }

        if (seconds > 0) {

            facts.put(AudioMetadata.DURATION_SECONDS.key(), String.format(Locale.ROOT, "%.3f", seconds));
        }
        facts.put(AudioMetadata.CODEC.key(), rendition.codec());

        if (rendition.channels() > 0) {

            facts.put(AudioMetadata.CHANNELS.key(), String.valueOf(rendition.channels()));
        }

        if (rendition.sampleRate() > 0) {

            facts.put(AudioMetadata.SAMPLE_RATE.key(), String.valueOf(rendition.sampleRate()));
        }

        return facts;
    }

    // The size bound is also written to ffmpeg as -fs, which stops writing at the limit and exits successfully,
    // so a file at or past the bound is a truncated one, never a complete one.
    private AudioProbe verify(final AudioRenditionSpec.Rendition rendition, final Path output, final Path work) {

        final long size = sizeOf(output, rendition);

        if (size >= options.maxOutputBytes()) {

            throw new AudioRefusedException(AudioRefusedException.Reason.OUTPUT_TOO_LARGE,
                RENDITION
                    + rendition.name()
                    + " would be at least "
                    + options.maxOutputBytes()
                    + " bytes, the most a rendition may be.");
        }
        final AudioProbe probed = probeRendition(rendition, output, work);

        if (probed.durationSeconds() > options.maxDuration().toSeconds()) {

            throw new AudioRefusedException(AudioRefusedException.Reason.TOO_LONG,
                "The audio plays for more than the " + options.maxDuration().toSeconds() + " s that are encoded.");
        }

        return probed;
    }

    private
        AudioProbe probeRendition(final AudioRenditionSpec.Rendition rendition, final Path output, final Path work) {

        final ProcessResult result = run(prober, FfmpegAudioCommands.probe(options, output), work);

        if (result.succeeded()) {

            final Optional<AudioProbe> probed = AudioProbe.parse(result.output());

            if (probed.isPresent() && AAC.equals(probed.get().codec())) {

                return probed.get();
            }
        }

        throw new AudioRefusedException(AudioRefusedException.Reason.ENCODING_FAILED,
            RENDITION + rendition.name() + " does not hold an AAC stream.");
    }

    private static long sizeOf(final Path output, final AudioRenditionSpec.Rendition rendition) {

        try {

            return Files.size(output);
        } catch (final IOException missing) {

            throw new AudioRefusedException(AudioRefusedException.Reason.ENCODING_FAILED,
                "ffmpeg reported success but wrote no rendition " + rendition.name() + ".", missing);
        }
    }

    // A program that cannot be started is a deployment without it, and a timeout or an interrupt says nothing
    // about the file: all three are worth another attempt, which is what AudioUnavailableException tells the queue.
    private ProcessResult run(final CommandRunner runner, final List<String> command, final Path work) {

        try {

            return runner.run(command, work);
        } catch (final ProcessFailure failure) {

            throw unavailable(failure);
        }
    }

    private AudioUnavailableException unavailable(final ProcessFailure failure) {

        return switch (failure.reason()) {

            case NOT_STARTED -> new AudioUnavailableException(AudioUnavailableException.Reason.TOOL_UNAVAILABLE,
                "Could not start "
                    + options.executable()
                    + " or the ffprobe beside it to render audio. Install "
                    + "ffmpeg, or name the one to run with ultima-nexus.file.audio.ffmpeg.executable.",
                failure);
            case TIMED_OUT -> new AudioUnavailableException(AudioUnavailableException.Reason.TIMED_OUT,
                "ffmpeg did not finish in time and was stopped.", failure);
            case INTERRUPTED -> new AudioUnavailableException(AudioUnavailableException.Reason.INTERRUPTED,
                "Interrupted while rendering audio.", failure);
            case WORKING_FILES, REFUSED -> new AudioUnavailableException(AudioUnavailableException.Reason.WORKING_FILES,
                "Could not collect the output of the audio tools.", failure);
        };
    }

    // The tail of a failed run's diagnostics, made safe to show: the working directory is replaced, control
    // characters become spaces, whitespace is collapsed and the length is bounded.
    private static String sanitised(final ProcessResult result, final Path work) {

        final String tail = result.diagnosticsTail(DIAGNOSTIC_TAIL * 2)
            .replace(work.toString(), "<work>")
            .replaceAll("\\p{Cntrl}", " ")
            .replaceAll("\\s+", " ")
            .strip();

        if (tail.length() <= DIAGNOSTIC_TAIL) {

            return tail;
        }

        return "…" + tail.substring(tail.length() - DIAGNOSTIC_TAIL);
    }

    private static List<Path> outputs(final Path work, final AudioRenditionSpec spec) {

        final List<Path> outputs = new ArrayList<>(spec.renditions().size());

        for (int index = 0; index < spec.renditions().size(); index++) {

            outputs.add(
                work.resolve("rendition-" + index + "." + spec.renditions().get(index).container().fileExtension()));
        }

        return outputs;
    }

    private static void copy(final UploadedFile source, final Path target) {

        try (InputStream content = source.openStream()) {

            Files.copy(content, target);
        } catch (final IOException failure) {

            throw new AudioUnavailableException(AudioUnavailableException.Reason.WORKING_FILES,
                "Could not hand the upload to ffmpeg.", failure);
        }
    }
}
