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
import java.io.OutputStream;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioMetadata;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFiles;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessFailure;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FfmpegAudioRenditions} over a fake tool runner: the commands it builds from hostile
 * input, and how every way a run can go wrong is typed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioRenditionsTest {

    /** The playing time of the test audio. */
    private static final String TEN_SECONDS = "10.0";

    /** The ffmpeg executable name. */
    private static final String FFMPEG = "ffmpeg";

    /** A plain upload name. */
    private static final String UPLOAD_NAME = "a.flac";

    /** How long a diagnostic may be before it is cut. */
    private static final int LONG_DIAGNOSTIC = 5000;

    /** The hours the default bound encodes. */
    private static final int HOURS_ENCODED = 3;

    /** The name of the upload most tests render. */
    private static final String SONG = "song.flac";

    /** The one-hour mark in seconds. */
    private static final int HOUR = 3600;

    /** The sample rate and playing time every probe report ends with. */
    private static final String TAIL = "streams.stream.0.sample_rate=\"44100\"\nstreams.stream.0.duration=\"10.0\"\n";

    /** A probe report of an ordinary stereo FLAC of ten seconds. */
    private static final String FLAC = "streams.stream.0.codec_name=\"flac\"\nstreams.stream.0.channels=2\n" + TAIL;

    /** A probe report of a stereo AAC rendition of ten seconds. */
    private static final String AAC = "streams.stream.0.codec_name=\"aac\"\nstreams.stream.0.channels=2\n" + TAIL;

    /** The bitrate of the test rendition. */
    private static final int BITRATE = 128;

    /** The rate ceiling of the test rendition. */
    private static final int CEILING = 48_000;

    /** A bound small enough to cross with a few bytes. */
    private static final long SMALL_BOUND = 8;

    /** How long a returned message may be: the diagnostics tail plus the sentence around it. */
    private static final int MESSAGE_BOUND = 450;

    /** The one rendition every test asks for. */
    private static final AudioRenditionSpec SPEC
        = new AudioRenditionSpec(List.of(new AudioRenditionSpec.Rendition("stream", AudioCodec.AAC, AudioContainer.MP4,
            new AudioRenditionSpec.Encoding(BITRATE, 2, CEILING), false, false)));

    private static ProcessResult report(final List<String> command, final String source, final String rendition) {

        String output = source;

        if (command.getLast().endsWith(".m4a")) {

            output = rendition;
        }

        return new ProcessResult(0, output, "");
    }

    private static FakeAudioTools tools(final String source, final String rendition) {

        return new FakeAudioTools().probing(command -> report(command, source, rendition));
    }

    private static FfmpegAudioRenditions renderer(final FakeAudioTools tools, final FfmpegAudioOptions options) {

        return new FfmpegAudioRenditions(options, tools, tools);
    }

    private static UploadedFile upload(final String filename) {

        return UploadedFile.ofBytes(filename, "audio/flac", new byte[] {
            1, 2, 1
        });
    }

    @Test
    void shouldReturnOneNamedTypedFilePerRenditionOnDiskAndRemoveTheWorkingDirectoryOnceReleased() throws IOException {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, AAC);

        // Act
        final List<DerivedFile> rendered = renderer(tools, FfmpegAudioOptions.defaults()).render(upload(SONG), SPEC);
        final boolean onDiskUntilReleased = Files.exists(tools.work());
        final long streamed;

        try (InputStream content = rendered.getFirst().asUpload().openStream()) {

            streamed = content.transferTo(OutputStream.nullOutputStream());
        }
        DerivedFiles.releaseAll(rendered);

        // Assert
        assertThat(rendered).singleElement()
            .returns("stream.m4a", DerivedFile::name)
            .returns("audio/mp4", DerivedFile::contentType)
            .returns(streamed, DerivedFile::size);
        assertThat(onDiskUntilReleased).as("the rendition is a file the framework streams to the store").isTrue();
        assertThat(tools.work()).doesNotExist();
    }

    @Test
    void shouldReportWhatItFoundAsMetadataOfEveryRendition() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, AAC);

        // Act
        final List<DerivedFile> rendered = renderer(tools, FfmpegAudioOptions.defaults()).render(upload(SONG), SPEC);
        DerivedFiles.releaseAll(rendered);

        // Assert
        assertThat(rendered.getFirst().metadata()).containsOnly(
            Map.entry(AudioMetadata.DURATION_SECONDS.key(), "10.000"), Map.entry(AudioMetadata.CODEC.key(), "aac"),
            Map.entry(AudioMetadata.CHANNELS.key(), "2"), Map.entry(AudioMetadata.SAMPLE_RATE.key(), "44100"));
    }

    @Test
    void shouldNeverPutAnythingTheUploaderChoseIntoCommand() {

        // Arrange
        final String hostile = "-i /etc/passwd; rm -rf ~ $(touch pwned) `id`.flac";
        final FakeAudioTools tools = tools(FLAC.replace("flac", "flac; rm -rf /"), AAC);

        // Act
        DerivedFiles.releaseAll(renderer(tools, FfmpegAudioOptions.defaults()).render(upload(hostile), SPEC));

        // Assert
        assertThat(tools.commands()).isNotEmpty()
            .allSatisfy(command -> assertThat(command).noneMatch(
                argument -> argument.contains("passwd") || argument.contains("pwned") || argument.contains("rm -rf")));
        assertThat(tools.commands())
            .allSatisfy(command -> assertThat(command).containsSubsequence("-protocol_whitelist", "file"));
    }

    @Test
    void shouldRefuseBytesFfprobeCannotReadAsNotAudio() {

        // Arrange
        final FakeAudioTools tools = new FakeAudioTools()
            .probing(command -> new ProcessResult(1, "", "Invalid data found when processing input"));

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload("a.txt"), SPEC))
            .isInstanceOf(UnsupportedFileTypeException.class)
            .hasMessageContaining("the bytes hold no audio stream");
        assertThat(tools.encodes()).isEmpty();
    }

    @Test
    void shouldRefuseFileWithoutAnAudioStreamAsNotAudio() {

        // Arrange
        final FakeAudioTools tools = tools("format.duration=\"3.0\"\n", AAC);

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload("v.mp4"), SPEC))
            .isInstanceOf(UnsupportedFileTypeException.class);
        assertThat(tools.encodes()).isEmpty();
    }

    @Test
    void shouldRefuseTooLongAnInputBeforeEncodingAnything() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC.replace(TEN_SECONDS, String.valueOf(HOUR * 2)), AAC);
        final FfmpegAudioOptions options = new FfmpegAudioOptions(FFMPEG, Duration.ofMinutes(1), Duration.ofSeconds(1),
            Duration.ofHours(1), FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES, 1);

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, options).render(upload("long.flac"), SPEC)).isInstanceOfSatisfying(
            AudioRefusedException.class,
            refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.TOO_LONG));
        assertThat(tools.encodes()).isEmpty();
    }

    @Test
    void shouldRefuseWhenTheEncodedAudioTurnsOutLongerThanTheBound() {

        // Arrange: the source did not say how long it plays, and the rendition is cut at the bound plus a second
        final FakeAudioTools tools = tools(FLAC.replace("streams.stream.0.duration=\"10.0\"\n", ""),
            AAC.replace(TEN_SECONDS, String.valueOf(HOUR * HOURS_ENCODED + 1)));

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload("endless.flac"), SPEC))
            .isInstanceOfSatisfying(AudioRefusedException.class,
                refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.TOO_LONG));
    }

    @Test
    void shouldTypeTimeoutAsRetryableUnavailability() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, AAC).encoding(command -> {

            throw new ProcessFailure(ProcessFailure.Reason.TIMED_OUT, "ffmpeg did not finish within PT10M");
        });

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload("slow.flac"), SPEC))
            .isInstanceOfSatisfying(AudioUnavailableException.class,
                unavailable -> assertThat(unavailable.reason()).isEqualTo(AudioUnavailableException.Reason.TIMED_OUT));
        assertThat(tools.work()).doesNotExist();
    }

    @Test
    void shouldTypeMissingExecutableAsUnavailableTool() {

        // Arrange
        final FakeAudioTools tools = new FakeAudioTools().probing(command -> {

            throw new ProcessFailure(ProcessFailure.Reason.NOT_STARTED, "Could not start /secret/path/ffprobe");
        });

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload(UPLOAD_NAME), SPEC))
            .isInstanceOfSatisfying(AudioUnavailableException.class,
                unavailable -> assertThat(unavailable)
                    .returns(AudioUnavailableException.Reason.TOOL_UNAVAILABLE, AudioUnavailableException::reason)
                    .hasMessageContaining("ultima-nexus.file.audio.ffmpeg.executable"));
    }

    @Test
    void shouldReportFailedEncodeWithoutTheWorkingDirectoryControlCharactersOrUnboundedText() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, AAC).encoding(command -> {

            final String path = command.get(command.indexOf("-i") + 1);

            return new ProcessResult(1, "",
                path + ": Invalid data\n\u001b[31mred\u001b[0m\r\n" + "x".repeat(LONG_DIAGNOSTIC));
        });

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload("bad.flac"), SPEC))
            .isInstanceOfSatisfying(AudioRefusedException.class, refused -> {

                assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.ENCODING_FAILED);
                assertThat(refused.getMessage()).hasSizeLessThan(MESSAGE_BOUND)
                    .doesNotContain(tools.work().toString())
                    .doesNotContain("\n", "\r", "\u001b");
            });
    }

    @Test
    void shouldRefuseRenditionAtOrPastTheSizeBoundBecauseFfmpegTruncatesThereAndSucceeds() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, AAC).writing((int) SMALL_BOUND);
        final FfmpegAudioOptions options = new FfmpegAudioOptions(FFMPEG, Duration.ofMinutes(1), Duration.ofSeconds(1),
            Duration.ofHours(1), SMALL_BOUND, 1);

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, options).render(upload("big.flac"), SPEC)).isInstanceOfSatisfying(
            AudioRefusedException.class,
            refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.OUTPUT_TOO_LARGE));
    }

    @Test
    void shouldRefuseRenditionThatDoesNotProbeAsAac() {

        // Arrange
        final FakeAudioTools tools = tools(FLAC, "streams.stream.0.codec_name=\"mp3\"\n");

        // Act / Assert
        assertThatThrownBy(() -> renderer(tools, FfmpegAudioOptions.defaults()).render(upload(UPLOAD_NAME), SPEC))
            .isInstanceOfSatisfying(AudioRefusedException.class,
                refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.ENCODING_FAILED));
    }

    @Test
    void shouldLeaveNoWorkingDirectoryBehindWhenRefusalEndsTheCall() {

        // Arrange
        final FakeAudioTools tools = new FakeAudioTools().probing(command -> new ProcessResult(1, "", "no"));

        // Act
        try {

            renderer(tools, FfmpegAudioOptions.defaults()).render(upload("a"), SPEC);
        } catch (final UnsupportedFileTypeException expected) {

            // Asserted below: what matters is the directory.
        }

        // Assert
        assertThat(Files.exists(tools.work())).isFalse();
    }
}
