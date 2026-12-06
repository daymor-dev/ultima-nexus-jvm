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

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;

/**
 * The ffprobe and ffmpeg invocations a conversion runs.
 *
 * <p>
 * Its own class so that the options making the run safe are asserted by a test rather than trusted to a
 * reader. Every argument is one element of a list handed to the process, never a string handed to a shell, and
 * every path is the renderer's own working file, never a name the uploader chose. Both programs are started
 * with:
 * </p>
 * <ul>
 * <li>{@code -protocol_whitelist file}, so a crafted file cannot make ffmpeg open a network address or a
 * pipe — the classic server-side request forgery through a playlist or a concatenation list — and
 * {@code -format_whitelist}, so only the audio demuxers read the upload: a file that is really an HLS or DASH
 * playlist, an {@code ffconcat} script or a SDP description is refused before it is parsed;</li>
 * <li>the {@code file:} prefix on every path, so a name is never taken for another protocol;</li>
 * <li>{@code -v error}, so a failure prints only what went wrong, and {@code -nostdin} so nothing waits on a
 * terminal.</li>
 * </ul>
 *
 * <p>
 * The encoding run additionally has {@code -xerror} (stop at the first error), {@code -t} (read no more than
 * the longest input plus one second, however long the file claims to be), {@code -fs} (write no more than the
 * largest rendition), {@code -threads}, {@code -map 0:a:0} with {@code -vn -sn -dn} (only the first audio stream;
 * an embedded cover is not a rendition), {@code -map_metadata -1} unless tags are kept, and
 * {@code -movflags +faststart}, which moves the MP4 index to the front so a player starts and seeks after the first
 * kilobytes of a byte-range download.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FfmpegAudioRenditions
 * @since  0.9.0
 */
final class FfmpegAudioCommands {

    /**
     * The demuxers an upload may be read by: the audio formats people attach, and nothing that can refer to
     * other files or addresses. {@code mov,mp4,m4a,3gp,3g2,mj2} and {@code matroska,webm} are single demuxers
     * with several names; the whitelist matches any of them.
     */
    static final String AUDIO_DEMUXERS
        = "mov,mp4,m4a,3gp,3g2,mj2,mp3,flac,wav,ogg,matroska,webm,aac,aiff,ac3,eac3,caf,w64,asf,ape,wv,dsf,amr,au";

    /** The name an upload is written under in the working directory: no extension, no uploader input. */
    static final String SOURCE = "source";

    /** The prefix every path carries, naming the {@code file} protocol. */
    private static final String FILE = "file:";

    /** The only protocol that may be opened. */
    private static final String FILE_PROTOCOL = "file";

    /** The value of {@code -map_metadata} that copies no tags. */
    private static final String NO_METADATA = "-1";

    /** The option naming the protocols that may be opened. */
    private static final String PROTOCOL_WHITELIST = "-protocol_whitelist";

    /** The option naming the demuxers that may read the input. */
    private static final String FORMAT_WHITELIST = "-format_whitelist";

    /** The option naming the log level. */
    private static final String LOG_LEVEL = "-v";

    /** The log level printing only what went wrong. */
    private static final String ERRORS_ONLY = "error";

    /** The option naming an input. */
    private static final String INPUT = "-i";

    /** The option choosing the audio codec of an output. */
    private static final String AUDIO_CODEC = "-c:a";

    private FfmpegAudioCommands() {

        // Not instantiable
    }

    /**
     * The command reporting the codec, channel count, sample rate and playing time of a file's first audio
     * stream.
     *
     * @param  options which ffprobe runs.
     * @param  input   the file to inspect.
     * @return         the command, program first.
     */
    static List<String> probe(final FfmpegAudioOptions options, final Path input) {

        return List.of(options.probeExecutable(), LOG_LEVEL, ERRORS_ONLY, PROTOCOL_WHITELIST, FILE_PROTOCOL,
            FORMAT_WHITELIST, AUDIO_DEMUXERS, "-select_streams", "a:0", "-show_entries",
            "stream=codec_name,channels,sample_rate,duration:format=duration", "-of", "flat", INPUT, FILE + input);
    }

    /**
     * The command encoding every rendition of the upload in a single run.
     *
     * @param  options the limits the run is under.
     * @param  spec    the renditions to produce.
     * @param  source  what ffprobe reported about the input.
     * @param  input   the uploaded file.
     * @param  outputs one file per rendition, in the spec's order.
     * @return         the command, program first.
     */
    static List<String> transcode(
        final FfmpegAudioOptions options, final AudioRenditionSpec spec, final AudioProbe source, final Path input,
        final List<Path> outputs) {

        final List<String> command = new ArrayList<>(List.of(options.executable(), "-nostdin", "-hide_banner",
            LOG_LEVEL, ERRORS_ONLY, "-xerror", PROTOCOL_WHITELIST, FILE_PROTOCOL, FORMAT_WHITELIST, AUDIO_DEMUXERS,
            "-t", String.valueOf(options.maxDuration().toSeconds() + 1), INPUT, FILE + input));

        for (int index = 0; index < spec.renditions().size(); index++) {

            command.addAll(output(options, spec.renditions().get(index), source, outputs.get(index)));
        }

        return Collections.unmodifiableList(command);
    }

    /**
     * Whether a rendition copies the source's AAC stream rather than encoding it.
     *
     * @param  rendition the rendition.
     * @param  source    what ffprobe reported about the input.
     * @return           {@code true} when the rendition allows copying and the source is AAC within the
     *                   rendition's channels and sample rate; an unknown channel count or rate never copies.
     */
    static boolean copies(final AudioRenditionSpec.Rendition rendition, final AudioProbe source) {

        return rendition.copyAac()
            && "aac".equals(source.codec())
            && source.channels() > 0
            && source.channels() <= rendition.channels()
            && source.sampleRate() > 0
            && source.sampleRate() <= rendition.maxSampleRate();
    }

    private static List<String> output(
        final FfmpegAudioOptions options, final AudioRenditionSpec.Rendition rendition, final AudioProbe source,
        final Path output) {

        final List<String> arguments = new ArrayList<>(
            List.of("-map", "0:a:0", "-vn", "-sn", "-dn", "-map_chapters", NO_METADATA, "-map_metadata"));

        if (rendition.keepMetadata()) {

            arguments.add("0");
        } else {

            arguments.add(NO_METADATA);
        }

        if (copies(rendition, source)) {

            arguments.addAll(List.of(AUDIO_CODEC, "copy"));
        } else {

            arguments.addAll(List.of(AUDIO_CODEC, "aac", "-b:a", rendition.bitrateKbps() + "k"));

            if (source.channels() == 0 || source.channels() > rendition.channels()) {

                arguments.addAll(List.of("-ac", String.valueOf(rendition.channels())));
            }

            if (source.sampleRate() == 0 || source.sampleRate() > rendition.maxSampleRate()) {

                arguments.addAll(List.of("-ar", String.valueOf(rendition.maxSampleRate())));
            }
        }
        arguments.addAll(List.of("-threads", String.valueOf(options.threads()), "-movflags", "+faststart", "-fs",
            String.valueOf(options.maxOutputBytes()), "-f", "mp4", FILE + output));

        return arguments;
    }
}
