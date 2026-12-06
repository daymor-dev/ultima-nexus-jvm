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
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FfmpegAudioCommands}: every option that makes a run safe is asserted, not trusted.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioCommandsTest {

    /** The codec of the test source. */
    private static final String FLAC = "flac";

    /** The rendition's name. */
    private static final String STREAM = "stream";

    /** The option fencing protocols. */
    private static final String PROTOCOLS = "-protocol_whitelist";

    /** The only protocol allowed. */
    private static final String FILE_PROTOCOL = "file";

    /** The option fencing demuxers. */
    private static final String FORMATS = "-format_whitelist";

    /** The prefix of every path. */
    private static final String FILE_PREFIX = "file:";

    /** The option choosing the codec. */
    private static final String AUDIO_CODEC = "-c:a";

    /** The option choosing the bitrate. */
    private static final String AUDIO_BITRATE = "-b:a";

    /** The AAC codec name. */
    private static final String AAC = "aac";

    /** The option choosing the tags. */
    private static final String METADATA = "-map_metadata";

    /** The options the commands are built with. */
    private static final FfmpegAudioOptions OPTIONS = FfmpegAudioOptions.defaults();

    /** The uploaded file. */
    private static final Path INPUT = Path.of("/tmp/work/source");

    /** The first rendition's file. */
    private static final Path FIRST = Path.of("/tmp/work/rendition-0.m4a");

    /** The second rendition's file. */
    private static final Path SECOND = Path.of("/tmp/work/rendition-1.m4a");

    /** The bitrate of the first rendition. */
    private static final int BITRATE = 128;

    /** A CD sample rate. */
    private static final int CD_RATE = 44_100;

    /** A studio sample rate, above the ceiling. */
    private static final int STUDIO_RATE = 96_000;

    /** The ceiling. */
    private static final int CEILING = 48_000;

    /** The option naming the input. */
    private static final String INPUT_OPTION = "-i";

    private static AudioRenditionSpec.Rendition rendition(
        final String name, final int channels, final boolean keepMetadata, final boolean copyAac) {

        return new AudioRenditionSpec.Rendition(name, AudioCodec.AAC, AudioContainer.MP4,
            new AudioRenditionSpec.Encoding(BITRATE, channels, CEILING), keepMetadata, copyAac);
    }

    private static List<String> encode(final AudioProbe source, final AudioRenditionSpec.Rendition... renditions) {

        final List<Path> outputs = List.of(FIRST, SECOND).subList(0, renditions.length);

        return FfmpegAudioCommands.transcode(OPTIONS, new AudioRenditionSpec(List.of(renditions)), source, INPUT,
            outputs);
    }

    @Test
    void shouldFenceTheInputBeforeNamingIt() {

        // Act
        final List<String> command = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition(STREAM, 2, false, false));

        // Assert
        assertThat(command.indexOf(PROTOCOLS)).isLessThan(command.indexOf(INPUT_OPTION));
        assertThat(command.get(command.indexOf(PROTOCOLS) + 1)).isEqualTo(FILE_PROTOCOL);
        assertThat(command.indexOf(FORMATS)).isLessThan(command.indexOf(INPUT_OPTION));
        assertThat(command.get(command.indexOf(FORMATS) + 1)).doesNotContain("hls", "concat", "sdp", "dash");
        assertThat(command).contains("-nostdin", "-xerror").contains(FILE_PREFIX + INPUT);
    }

    @Test
    void shouldBoundTheDurationReadAndTheBytesWritten() {

        // Act
        final List<String> command = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition(STREAM, 2, false, false));

        // Assert
        assertThat(command.get(command.indexOf("-t") + 1))
            .isEqualTo(String.valueOf(OPTIONS.maxDuration().toSeconds() + 1));
        assertThat(command.get(command.indexOf("-fs") + 1)).isEqualTo(String.valueOf(OPTIONS.maxOutputBytes()));
        assertThat(command.get(command.indexOf("-threads") + 1)).isEqualTo("1");
    }

    @Test
    void shouldWriteAnMp4WithTheIndexAtTheFrontAndOnlyTheFirstAudioStream() {

        // Act
        final List<String> command = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition(STREAM, 2, false, false));

        // Assert
        assertThat(command).containsSubsequence("-map", "0:a:0", "-vn", "-sn", "-dn")
            .containsSubsequence(AUDIO_CODEC, AAC, AUDIO_BITRATE, BITRATE + "k")
            .containsSubsequence("-movflags", "+faststart", "-fs")
            .containsSubsequence("-f", "mp4", FILE_PREFIX + FIRST);
    }

    @Test
    void shouldDropTagsUnlessTheRenditionKeepsThem() {

        // Act
        final List<String> dropped = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition("a", 2, false, false));
        final List<String> kept = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition("a", 2, true, false));

        // Assert
        assertThat(dropped).containsSubsequence(METADATA, "-1");
        assertThat(kept).containsSubsequence(METADATA, "0");
    }

    @Test
    void shouldDownMixAndResampleOnlyWhatExceedsTheCeilings() {

        // Act
        final List<String> loud = encode(new AudioProbe(FLAC, 6, STUDIO_RATE, 1), rendition("a", 2, false, false));
        final List<String> within = encode(new AudioProbe(FLAC, 1, CD_RATE, 1), rendition("a", 2, false, false));
        final List<String> unknown = encode(new AudioProbe(FLAC, 0, 0, 1), rendition("a", 2, false, false));

        // Assert
        assertThat(loud).containsSubsequence("-ac", "2").containsSubsequence("-ar", String.valueOf(CEILING));
        assertThat(within).doesNotContain("-ac", "-ar");
        assertThat(unknown).contains("-ac", "-ar");
    }

    @Test
    void shouldCopyAnAacSourceOnlyWhenAskedToAndWithinTheLimits() {

        // Act
        final List<String> copied = encode(new AudioProbe(AAC, 2, CD_RATE, 1), rendition("a", 2, false, true));
        final List<String> notAsked = encode(new AudioProbe(AAC, 2, CD_RATE, 1), rendition("a", 2, false, false));
        final List<String> tooWide = encode(new AudioProbe(AAC, 2, CD_RATE, 1), rendition("a", 1, false, true));
        final List<String> notAac = encode(new AudioProbe("mp3", 2, CD_RATE, 1), rendition("a", 2, false, true));

        // Assert
        assertThat(copied).containsSubsequence(AUDIO_CODEC, "copy").doesNotContain(AUDIO_BITRATE);
        assertThat(notAsked).containsSubsequence(AUDIO_CODEC, AAC);
        assertThat(tooWide).containsSubsequence(AUDIO_CODEC, AAC);
        assertThat(notAac).containsSubsequence(AUDIO_CODEC, AAC);
    }

    @Test
    void shouldEncodeEveryRenditionInOneRunFromOneInput() {

        // Act
        final List<String> command = encode(new AudioProbe(FLAC, 2, CD_RATE, 1), rendition("a", 2, false, false),
            rendition("b", 1, false, false));

        // Assert
        assertThat(command.stream().filter(INPUT_OPTION::equals).count()).isEqualTo(1);
        assertThat(command).contains(FILE_PREFIX + FIRST, FILE_PREFIX + SECOND);
    }

    @Test
    void shouldProbeUnderTheSameFenceAndNameTheFileWithItsProtocol() {

        // Act
        final List<String> command = FfmpegAudioCommands.probe(OPTIONS, INPUT);

        // Assert
        assertThat(command.getFirst()).isEqualTo("ffprobe");
        assertThat(command).containsSubsequence(PROTOCOLS, FILE_PROTOCOL, FORMATS)
            .containsSubsequence(INPUT_OPTION, FILE_PREFIX + INPUT)
            .containsSubsequence("-of", "flat");
    }
}
