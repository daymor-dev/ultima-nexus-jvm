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
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessRunner;

/**
 * The real ffmpeg an integration test generates audio with and inspects renditions with.
 *
 * <p>
 * Audio is generated with ffmpeg's {@code lavfi} sine source, so no binary fixture is committed and every
 * format is a few kilobytes. The tools are the ones the application would run: the executable named by
 * {@code ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE}, otherwise {@code ffmpeg} on the {@code PATH}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AudioFixtures {

    /** The environment variable naming the ffmpeg the application runs. */
    static final String EXECUTABLE_VARIABLE = "ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE";

    /** How long a generated sine plays, in seconds. */
    static final int SECONDS = 2;

    /** The bitrate of the test rendition. */
    static final int BITRATE = 96;

    /** The sample rate ceiling of the test rendition. */
    static final int CEILING = 48_000;

    /** The rendition name the tests declare. */
    static final String STREAM = "stream";

    /** The option choosing the audio codec. */
    static final String AUDIO_CODEC = "-c:a";

    /** The mpegts muxer name. */
    static final String MPEGTS = "mpegts";

    /** The ffmpeg run when the variable is not set. */
    private static final String ON_PATH = "ffmpeg";

    /** How long generating or inspecting one file may take. */
    private static final Duration TOOL_TIMEOUT = Duration.ofSeconds(60);

    /** How long one conversion may take in the tests. */
    private static final Duration CONVERSION_TIMEOUT = Duration.ofMinutes(2);

    /** The size of an MP4 box header: four bytes of size, four of type. */
    private static final int BOX_HEADER = 8;

    /** The length of an MP4 box type. */
    private static final int BOX_TYPE = 4;

    /** How much of a failing tool's diagnostics a message carries. */
    private static final int DIAGNOSTICS = 500;

    /** The log level option. */
    private static final String LOG_LEVEL = "-v";

    /** The log level printing only errors. */
    private static final String ERRORS = "error";

    /** The option disabling the terminal input. */
    private static final String NO_STDIN = "-nostdin";

    /** The lavfi input format. */
    private static final String LAVFI = "lavfi";

    private AudioFixtures() {

        // Not instantiable
    }

    /**
     * Skips the calling test class unless ffmpeg and ffprobe start, saying what was looked for.
     */
    static void requireFfmpeg() {

        final String unavailable = unavailableReason();
        Assumptions.assumeTrue(unavailable == null,
            () -> "ffmpeg is not available, so the audio renderer was not run: " + unavailable);
    }

    /**
     * The ffmpeg this test run uses.
     *
     * @return the executable.
     */
    static String executable() {

        return Objects.requireNonNullElse(System.getenv(EXECUTABLE_VARIABLE), ON_PATH);
    }

    /**
     * The options a test renders with.
     *
     * @param  maxDuration the longest input encoded.
     * @param  maxBytes    the most bytes one rendition may be.
     * @return             the options, with the real ffmpeg and generous timeouts.
     */
    static FfmpegAudioOptions options(final Duration maxDuration, final long maxBytes) {

        return new FfmpegAudioOptions(executable(), CONVERSION_TIMEOUT, TOOL_TIMEOUT, maxDuration, maxBytes, 1);
    }

    /**
     * A one-rendition set, named {@value #STREAM}, with the test bitrate.
     *
     * @param  channels     the most channels kept.
     * @param  keepMetadata whether tags are copied.
     * @param  copyAac      whether an AAC source is copied.
     * @return              the set.
     */
    static AudioRenditionSpec spec(final int channels, final boolean keepMetadata, final boolean copyAac) {

        return new AudioRenditionSpec(List.of(new AudioRenditionSpec.Rendition(STREAM, AudioCodec.AAC,
            AudioContainer.MP4, new AudioRenditionSpec.Encoding(BITRATE, channels, CEILING), keepMetadata, copyAac)));
    }

    /**
     * Reads a generated file as an upload.
     *
     * @param  file        the file.
     * @return             the upload, declared as audio whatever its bytes are.
     * @throws IOException when the file cannot be read.
     */
    static UploadedFile upload(final Path file) throws IOException {

        return new UploadedFile(file.getFileName().toString(), "audio/*", Files.size(file),
            () -> Files.newInputStream(file));
    }

    /**
     * Generates a sine wave with ffmpeg.
     *
     * @param  directory where the file is written.
     * @param  name      the file name; its extension chooses the container.
     * @param  options   output options, such as the codec and the channel count.
     * @return           the file.
     */
    static Path sine(final Path directory, final String name, final String... options) {

        return sine(directory, name, SECONDS, options);
    }

    /**
     * Generates a sine wave of a chosen length with ffmpeg.
     *
     * @param  directory where the file is written.
     * @param  name      the file name; its extension chooses the container.
     * @param  seconds   how long it plays.
     * @param  options   output options, such as the codec and the channel count.
     * @return           the file.
     */
    static Path sine(final Path directory, final String name, final int seconds, final String... options) {

        final Path file = directory.resolve(name);
        final List<String> command = new ArrayList<>(List.of(executable(), NO_STDIN, LOG_LEVEL, ERRORS, "-y", "-f",
            LAVFI, "-i", "sine=frequency=440:sample_rate=44100:duration=" + seconds));
        command.addAll(List.of(options));
        command.add(file.toString());
        run(command, directory);

        return file;
    }

    /**
     * Generates a video-only file: not audio, whatever its container says.
     *
     * @param  directory where the file is written.
     * @param  name      the file name.
     * @return           the file.
     */
    static Path video(final Path directory, final String name) {

        final Path file = directory.resolve(name);
        run(List.of(executable(), NO_STDIN, LOG_LEVEL, ERRORS, "-y", "-f", LAVFI, "-i",
            "testsrc=duration=1:size=64x64:rate=5", "-pix_fmt", "yuv420p", file.toString()), directory);

        return file;
    }

    /**
     * Asks ffprobe for entries of the first stream and the container of bytes.
     *
     * @param  directory where the bytes are written for the probe.
     * @param  content   the file's bytes.
     * @return           ffprobe's {@code flat} report.
     */
    static String probe(final Path directory, final byte[] content) {

        try {

            final Path file = Files.createTempFile(directory, "probe", ".bin");
            Files.write(file, content);

            return run(List.of(probeExecutable(), LOG_LEVEL, ERRORS, "-show_entries",
                "stream=codec_name,channels,sample_rate,bit_rate:format=duration,format_name:format_tags", "-of",
                "flat", file.toString()), directory).output();
        } catch (final IOException failure) {

            throw new IllegalStateException(failure);
        }
    }

    /**
     * Reads one value of ffprobe's flat report.
     *
     * @param  report the report.
     * @param  key    the key, such as {@code streams.stream.0.codec_name}.
     * @return        the value without quotes, or {@code null} when absent.
     */
    static String value(final String report, final String key) {

        return report.lines()
            .filter(line -> line.startsWith(key + "="))
            .map(line -> line.substring(key.length() + 1).replace("\"", ""))
            .findFirst()
            .orElse(null);
    }

    /**
     * The top-level boxes of an MP4 file, in file order.
     *
     * @param  mp4 the file's bytes.
     * @return     the four-character types, such as {@code [ftyp, moov, mdat]}.
     */
    static List<String> boxes(final byte[] mp4) {

        final List<String> types = new ArrayList<>();
        final ByteBuffer buffer = ByteBuffer.wrap(mp4);
        int offset = 0;
        long size = BOX_HEADER;

        while (size >= BOX_HEADER && offset + BOX_HEADER <= mp4.length) {

            size = Integer.toUnsignedLong(buffer.getInt(offset));
            types.add(new String(mp4, offset + BOX_TYPE, BOX_TYPE, StandardCharsets.US_ASCII));
            offset += (int) size;
        }

        return types;
    }

    private static String probeExecutable() {

        return new FfmpegAudioOptions(executable(), TOOL_TIMEOUT, TOOL_TIMEOUT, TOOL_TIMEOUT, 1, 1).probeExecutable();
    }

    // Why the tests cannot run, or null when ffmpeg and ffprobe both start.
    private static String unavailableReason() {

        return problemWith(executable()).or(() -> problemWith(probeExecutable())).orElse(null);
    }

    private static Optional<String> problemWith(final String program) {

        try {

            final Process process = new ProcessBuilder(program, "-version").redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .start();

            return exitProblem(program, process);
        } catch (final IOException failure) {

            return Optional.of(program
                + " cannot be started ("
                + failure.getMessage()
                + "). Install ffmpeg, or set "
                + EXECUTABLE_VARIABLE
                + " to it.");
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();

            return Optional.of(program + " -version was interrupted");
        }
    }

    private static Optional<String> exitProblem(final String program, final Process process)
        throws InterruptedException {

        if (!process.waitFor(TOOL_TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {

            process.destroyForcibly();

            return Optional.of(program + " -version did not finish in " + TOOL_TIMEOUT);
        }

        if (process.exitValue() == 0) {

            return Optional.empty();
        }

        return Optional.of(program + " -version exited with status " + process.exitValue());
    }

    private static ProcessResult run(final List<String> command, final Path directory) {

        final ProcessResult result = new ProcessRunner(TOOL_TIMEOUT).run(command, directory);

        if (!result.succeeded()) {

            throw new IllegalStateException(command.getFirst() + " failed: " + result.diagnosticsTail(DIAGNOSTICS));
        }

        return result;
    }
}
