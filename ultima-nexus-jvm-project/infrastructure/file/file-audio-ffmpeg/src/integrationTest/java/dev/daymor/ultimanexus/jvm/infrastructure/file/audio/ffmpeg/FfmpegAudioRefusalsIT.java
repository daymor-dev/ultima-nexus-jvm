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
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.file.AudioUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFiles;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult;
import dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for what {@link FfmpegAudioRenditions} refuses, against the real ffmpeg and ffprobe: bytes
 * that are not audio, playlists and scripts that name other files or addresses, input that is too long, output
 * that is too large, a run that outlives its bound and a host without ffmpeg.
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The one named by {@code ULTIMA_NEXUS_FILE_AUDIO_FFMPEG_EXECUTABLE}, otherwise
 * {@code ffmpeg} on the {@code PATH}. Without it every test is skipped, and the skip names what was looked for.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioRefusalsIT {

    /** The opening of an HLS playlist with one two-second segment. */
    private static final String PLAYLIST_HEAD = "#EXTM3U\n#EXT-X-TARGETDURATION:2\n#EXTINF:2,\n";

    /** The end of an HLS playlist. */
    private static final String PLAYLIST_END = "\n#EXT-X-ENDLIST\n";

    /** A rendition bound a two-second AAC cannot stay under. */
    private static final long TINY_OUTPUT = 2_000;

    /** The longest the probe in the fence test may take. */
    private static final Duration PROBE_TIMEOUT = Duration.ofSeconds(30);

    /** The directory each test works in. */
    @TempDir
    private Path directory;

    @BeforeAll
    static void requireFfmpeg() {

        AudioFixtures.requireFfmpeg();
    }

    private void render(final Path source, final FfmpegAudioOptions options) throws IOException {

        DerivedFiles.releaseAll(new FfmpegAudioRenditions(options).render(AudioFixtures.upload(source),
            AudioFixtures.spec(2, false, false)));
    }

    private FfmpegAudioOptions defaults() {

        return AudioFixtures.options(Duration.ofHours(1), FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES);
    }

    @Test
    void shouldRefuseTextFileAsNotAudio() throws IOException {

        // Arrange
        final Path text = Files.writeString(directory.resolve("notes.mp3"), "this is not audio at all\n");

        // Act / Assert
        assertThatThrownBy(() -> render(text, defaults())).isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void shouldRefuseVideoWithoutAnAudioStreamAsNotAudio() throws IOException {

        // Arrange
        final Path video = AudioFixtures.video(directory, "clip.mp4");

        // Act / Assert
        assertThatThrownBy(() -> render(video, defaults())).isInstanceOf(UnsupportedFileTypeException.class);
    }

    @Test
    void shouldNotFollowPlaylistsOrConcatScriptsToOtherFilesOrAddresses() throws IOException {

        // Arrange: the target exists and is perfectly good audio; a playlist or script naming it must still be refused
        final Path target = AudioFixtures.sine(directory, "target.wav");
        final Path segment
            = AudioFixtures.sine(directory, "segment.ts", AudioFixtures.AUDIO_CODEC, "aac", "-f", AudioFixtures.MPEGTS);
        final Path hls = Files.writeString(directory.resolve("list.m3u8"), PLAYLIST_HEAD + segment + PLAYLIST_END);
        final Path concat
            = Files.writeString(directory.resolve("list.ffconcat"), "ffconcat version 1.0\nfile '" + target + "'\n");
        final Path remote = Files.writeString(directory.resolve("remote.m3u8"),
            PLAYLIST_HEAD + "http://127.0.0.1:9/x.ts" + PLAYLIST_END);

        // Act / Assert
        assertThatThrownBy(() -> render(hls, defaults())).isInstanceOf(UnsupportedFileTypeException.class);
        assertThatThrownBy(() -> render(concat, defaults())).isInstanceOf(UnsupportedFileTypeException.class);
        assertThatThrownBy(() -> render(remote, defaults())).isInstanceOf(UnsupportedFileTypeException.class);
    }

    // The renderer names the upload without an extension, which ffmpeg alone already declines to read as a playlist;
    // this proves the demuxer whitelist on its own, with a name that would let the HLS demuxer in.
    @Test
    void shouldFenceTheProbeToAudioDemuxersEvenForPlaylistNamedAsOne() throws IOException {

        // Arrange
        final Path segment
            = AudioFixtures.sine(directory, "piece.ts", AudioFixtures.AUDIO_CODEC, "aac", "-f", AudioFixtures.MPEGTS);
        final Path playlist
            = Files.writeString(directory.resolve("named.m3u8"), PLAYLIST_HEAD + segment + PLAYLIST_END);
        final List<String> fenced = FfmpegAudioCommands.probe(defaults(), playlist);
        final List<String> unfenced = new ArrayList<>(fenced);
        final int whitelist = unfenced.indexOf("-format_whitelist");
        unfenced.remove(whitelist);
        unfenced.remove(whitelist);
        final ProcessRunner runner = new ProcessRunner(PROBE_TIMEOUT);

        // Act
        final ProcessResult withFence = runner.run(fenced, directory);
        final ProcessResult withoutFence = runner.run(unfenced, directory);

        // Assert
        assertThat(withoutFence.succeeded()).as("without the whitelist the HLS demuxer reads the playlist").isTrue();
        assertThat(withFence.succeeded()).as("with it the playlist is refused").isFalse();
    }

    @Test
    void shouldRefuseInputLongerThanTheBound() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "long.flac");
        final FfmpegAudioOptions options
            = AudioFixtures.options(Duration.ofSeconds(1), FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES);

        // Act / Assert
        assertThatThrownBy(() -> render(flac, options)).isInstanceOfSatisfying(AudioRefusedException.class,
            refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.TOO_LONG));
    }

    @Test
    void shouldRefuseRenditionLargerThanTheBound() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "big.flac");
        final FfmpegAudioOptions options = AudioFixtures.options(Duration.ofHours(1), TINY_OUTPUT);

        // Act / Assert
        assertThatThrownBy(() -> render(flac, options)).isInstanceOfSatisfying(AudioRefusedException.class,
            refused -> assertThat(refused.reason()).isEqualTo(AudioRefusedException.Reason.OUTPUT_TOO_LARGE));
    }

    @Test
    void shouldStopFfmpegAndReportTimeoutWhenItOutlivesTheBound() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "slow.flac");
        final FfmpegAudioOptions tiny = new FfmpegAudioOptions(AudioFixtures.executable(), Duration.ofMillis(1),
            PROBE_TIMEOUT, Duration.ofHours(1), FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES, 1);

        // Act / Assert
        assertThatThrownBy(() -> render(flac, tiny)).isInstanceOfSatisfying(AudioUnavailableException.class,
            unavailable -> assertThat(unavailable.reason()).isEqualTo(AudioUnavailableException.Reason.TIMED_OUT));
    }

    @Test
    void shouldReportMissingFfmpegAsUnavailableTool() throws IOException {

        // Arrange
        final Path flac = AudioFixtures.sine(directory, "any.flac");
        final FfmpegAudioOptions missing = new FfmpegAudioOptions(directory.resolve("no-such-ffmpeg").toString(),
            Duration.ofMinutes(1), PROBE_TIMEOUT, Duration.ofHours(1), FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES, 1);

        // Act / Assert
        assertThatThrownBy(() -> render(flac, missing)).isInstanceOfSatisfying(AudioUnavailableException.class,
            unavailable -> assertThat(unavailable.reason())
                .isEqualTo(AudioUnavailableException.Reason.TOOL_UNAVAILABLE));
    }
}
