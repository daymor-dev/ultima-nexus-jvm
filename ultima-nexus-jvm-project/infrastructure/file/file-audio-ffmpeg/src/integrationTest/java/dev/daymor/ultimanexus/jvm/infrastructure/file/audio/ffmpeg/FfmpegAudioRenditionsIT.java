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
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.daymor.ultimanexus.jvm.annotation.AudioCodec;
import dev.daymor.ultimanexus.jvm.annotation.AudioContainer;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioMetadata;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFiles;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

/**
 * Integration tests for what {@link FfmpegAudioRenditions} produces, against the real ffmpeg and ffprobe, on sine
 * waves the test generates.
 *
 * <p>
 * A rendition is proved by reading it back with ffprobe, not by checking it is non-empty: its codec, container,
 * channel count, sample rate and duration are measured, and the order of its MP4 boxes shows the index sits
 * before the audio data, which is what makes it start playing from the first bytes of a ranged download.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The one named by {@code ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE}, otherwise
 * {@code ffmpeg} on the {@code PATH}. Without it every test is skipped, and the skip names what was looked for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioRenditionsIT {

    /** The variant the stream rendition is read by. */
    private static final String STREAM_VARIANT = "stream.m4a";

    /** The MP4 index box. */
    private static final String MOOV = "moov";

    /** The MP4 audio data box. */
    private static final String MDAT = "mdat";

    /** The sample rate ffmpeg's sine source writes. */
    private static final int CD_RATE = 44_100;

    /** A studio sample rate, above the ceiling. */
    private static final int STUDIO_RATE = 96_000;

    /** The tolerance when comparing a duration, in seconds: AAC pads to whole frames. */
    private static final double TOLERANCE = 0.25;

    /** The bit rate a re-encode at the lowest declared bitrate would stay under. */
    private static final int REENCODE_CEILING = 64_000;

    /** The bitrate the AAC source is encoded at. */
    private static final String SOURCE_BITRATE = "128k";

    /** The lowest bitrate a rendition declares. */
    private static final int LOW_BITRATE = 32;

    /** The bitrate of the preview rendition. */
    private static final int PREVIEW_BITRATE = 48;

    /** The key of the stream's codec in ffprobe's flat report. */
    private static final String CODEC = "streams.stream.0.codec_name";

    /** The key of the stream's channels. */
    private static final String CHANNELS = "streams.stream.0.channels";

    /** The key of the stream's sample rate. */
    private static final String RATE = "streams.stream.0.sample_rate";

    /** The key of the stream's bit rate. */
    private static final String BIT_RATE = "streams.stream.0.bit_rate";

    /** The codec every rendition has. */
    private static final String AAC = "aac";

    /** The option choosing the channel count. */
    private static final String CHANNEL_OPTION = "-ac";

    /** The tag the tests hide in a source. */
    private static final String SECRET = "Secret Title";

    /** How long the large master plays, in seconds. */
    private static final int MASTER_SECONDS = 600;

    /** The most the rendering thread may allocate while it renders and streams the large master. */
    private static final long ALLOCATION_BOUND = 4L * 1024 * 1024;

    /** The name of the large master. */
    private static final String MASTER = "master.wav";

    /** How many times larger than the allocation bound the master is at least. */
    private static final long MASTER_FACTOR = 8;

    /** The directory each test works in. */
    @TempDir
    private Path directory;

    @BeforeAll
    static void requireFfmpeg() {

        AudioFixtures.requireFfmpeg();
    }

    // The rendition is read into memory and its files released at once, so a test inspecting the bytes leaves no
    // working directory behind.
    private DerivedFile renderOne(final Path source, final AudioRenditionSpec spec) throws IOException {

        final List<DerivedFile> rendered
            = new FfmpegAudioRenditions(FfmpegAudioOptions.defaults()).render(AudioFixtures.upload(source), spec);

        try {

            final DerivedFile first = rendered.getFirst();

            return new DerivedFile(first.name(), first.contentType(), first.content(), first.metadata());
        } finally {

            DerivedFiles.releaseAll(rendered);
        }
    }

    private String probed(final DerivedFile rendition) {

        return AudioFixtures.probe(directory, rendition.content());
    }

    @Test
    void shouldEncodeFlacToStreamableAacInMp4WithTheIndexBeforeTheAudio() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "song.flac", CHANNEL_OPTION, "2");

        // Act
        final DerivedFile rendition = renderOne(flac, AudioFixtures.spec(2, false, false));
        final String report = probed(rendition);
        final List<String> boxes = AudioFixtures.boxes(rendition.content());

        // Assert
        assertThat(rendition).returns(STREAM_VARIANT, DerivedFile::name).returns("audio/mp4", DerivedFile::contentType);
        assertThat(AudioFixtures.value(report, CODEC)).isEqualTo(AAC);
        assertThat(AudioFixtures.value(report, CHANNELS)).isEqualTo("2");
        assertThat(AudioFixtures.value(report, RATE)).isEqualTo(String.valueOf(CD_RATE));
        assertThat(Double.parseDouble(AudioFixtures.value(report, "format.duration"))).isCloseTo(AudioFixtures.SECONDS,
            offset(TOLERANCE));
        assertThat(AudioFixtures.value(report, "format.format_name")).contains("mp4");
        assertThat(boxes).startsWith("ftyp").contains(MOOV, MDAT);
        assertThat(boxes.indexOf(MOOV)).as("faststart: the index precedes the audio data")
            .isLessThan(boxes.indexOf(MDAT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "song.wav", "song.aiff", "song.flac", "song.ogg", "song.mka", "song.m4a", "song.aac"
    })
    void shouldAcceptTheAudioFormatsPeopleUpload(final String name) throws IOException {

        // Arrange
        final Path source = AudioFixtures.sine(directory, name);

        // Act
        final DerivedFile rendition = renderOne(source, AudioFixtures.spec(2, false, false));

        // Assert
        assertThat(AudioFixtures.value(probed(rendition), CODEC)).isEqualTo(AAC);
    }

    @Test
    void shouldDownMixSurroundAndResampleStudioRateToTheDeclaredCeilings() throws IOException {

        // Arrange
        final Path surround
            = AudioFixtures.sine(directory, MASTER, CHANNEL_OPTION, "6", "-ar", String.valueOf(STUDIO_RATE));

        // Act
        final String report = probed(renderOne(surround, AudioFixtures.spec(2, false, false)));

        // Assert
        assertThat(AudioFixtures.value(report, CHANNELS)).isEqualTo("2");
        assertThat(AudioFixtures.value(report, RATE)).isEqualTo(String.valueOf(AudioFixtures.CEILING));
    }

    @Test
    void shouldKeepMonoMonoAndNeverUpMix() throws IOException {

        // Arrange
        final Path mono = AudioFixtures.sine(directory, "voice.wav", CHANNEL_OPTION, "1");

        // Act
        final String report = probed(renderOne(mono, AudioFixtures.spec(2, false, false)));

        // Assert
        assertThat(AudioFixtures.value(report, CHANNELS)).isEqualTo("1");
    }

    @Test
    void shouldDropTheSourceTagsUnlessTheRenditionKeepsThem() throws IOException {

        // Arrange
        final Path tagged = AudioFixtures.sine(directory, "tagged.flac", "-metadata", "title=" + SECRET);

        // Act
        final String dropped = probed(renderOne(tagged, AudioFixtures.spec(2, false, false)));
        final String kept = probed(renderOne(tagged, AudioFixtures.spec(2, true, false)));

        // Assert
        assertThat(dropped).doesNotContain(SECRET);
        assertThat(kept).contains(SECRET);
    }

    @Test
    void shouldCopyAnAacSourceInsteadOfEncodingItAgainWhenAsked() throws IOException {

        // Arrange: encoded at 128 kbit/s, far above the 32 kbit/s a re-encode would target
        final Path aac
            = AudioFixtures.sine(directory, "already.m4a", AudioFixtures.AUDIO_CODEC, AAC, "-b:a", SOURCE_BITRATE);
        final AudioRenditionSpec lowBitrate = new AudioRenditionSpec(
            List.of(new AudioRenditionSpec.Rendition(AudioFixtures.STREAM, AudioCodec.AAC, AudioContainer.MP4,
                new AudioRenditionSpec.Encoding(LOW_BITRATE, 2, AudioFixtures.CEILING), false, true)));

        // Act
        final String report = probed(renderOne(aac, lowBitrate));

        // Assert
        assertThat(AudioFixtures.value(report, CODEC)).isEqualTo(AAC);
        assertThat(Integer.parseInt(AudioFixtures.value(report, BIT_RATE))).isGreaterThan(REENCODE_CEILING);
    }

    @Test
    void shouldRenderEveryDeclaredRenditionInOrder() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "two.flac");
        final AudioRenditionSpec two = new AudioRenditionSpec(List.of(
            new AudioRenditionSpec.Rendition(AudioFixtures.STREAM, AudioCodec.AAC, AudioContainer.MP4,
                new AudioRenditionSpec.Encoding(AudioFixtures.BITRATE, 2, AudioFixtures.CEILING), false, false),
            new AudioRenditionSpec.Rendition("preview", AudioCodec.AAC, AudioContainer.MP4,
                new AudioRenditionSpec.Encoding(PREVIEW_BITRATE, 1, AudioFixtures.CEILING), false, false)));

        // Act
        final List<DerivedFile> rendered
            = new FfmpegAudioRenditions(FfmpegAudioOptions.defaults()).render(AudioFixtures.upload(flac), two);

        DerivedFiles.releaseAll(rendered);

        // Assert
        assertThat(rendered).extracting(DerivedFile::name).containsExactly(STREAM_VARIANT, "preview.m4a");
    }

    // The proof a rendition is never held whole: the thread that renders and streams a ten-minute stereo master
    // allocates a few buffers, not the master and not the rendition. Measured on the calling thread, which runs the
    // copy of the upload, the process and the stream to the store.
    @Test
    void shouldRenderAndStreamTenMinuteMasterWithoutHoldingItsRenditionInMemory() throws IOException {

        // Arrange
        final Path master = AudioFixtures.sine(directory, MASTER, MASTER_SECONDS, CHANNEL_OPTION, "2");
        final UploadedFile upload = AudioFixtures.upload(master);
        final com.sun.management.ThreadMXBean threads
            = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        final long thread = Thread.currentThread().threadId();
        final long before = threads.getThreadAllocatedBytes(thread);

        // Act
        final List<DerivedFile> rendered = new FfmpegAudioRenditions(FfmpegAudioOptions.defaults()).render(upload,
            AudioFixtures.spec(2, false, false));
        final long streamed;

        try (InputStream content = rendered.getFirst().asUpload().openStream()) {

            streamed = content.transferTo(OutputStream.nullOutputStream());
        }
        final long allocated = threads.getThreadAllocatedBytes(thread) - before;
        final Map<String, String> metadata = rendered.getFirst().metadata();
        DerivedFiles.releaseAll(rendered);

        // Assert
        assertThat(Files.size(master)).as("a master far larger than the bound below")
            .isGreaterThan(ALLOCATION_BOUND * MASTER_FACTOR);
        assertThat(streamed).as("the rendition itself is larger than the bound below").isGreaterThan(ALLOCATION_BOUND);
        assertThat(allocated).as("bytes allocated by the rendering thread").isLessThan(ALLOCATION_BOUND);
        assertThat(Double.parseDouble(metadata.get(AudioMetadata.DURATION_SECONDS.key()))).isCloseTo(MASTER_SECONDS,
            offset(1.0));
        assertThat(metadata).containsEntry(AudioMetadata.CODEC.key(), AAC)
            .containsEntry(AudioMetadata.CHANNELS.key(), "2");
    }
}
