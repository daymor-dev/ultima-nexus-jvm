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

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FfmpegAudioOptions}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegAudioOptionsTest {

    /** The ffmpeg executable name. */
    private static final String FFMPEG = "ffmpeg";

    /** The default longest input, in hours. */
    private static final long DEFAULT_HOURS = 3;

    /** A usable timeout. */
    private static final Duration SECOND = Duration.ofSeconds(1);

    /** A usable size bound. */
    private static final long BYTES = 1000;

    private static
        FfmpegAudioOptions with(final String executable, final Duration timeout, final long bytes, final int threads) {

        return new FfmpegAudioOptions(executable, timeout, SECOND, SECOND, bytes, threads);
    }

    @Test
    void shouldNameTheProbeBesideTheFfmpeg() {

        // Act / Assert
        assertThat(with("/opt/ffmpeg/bin/ffmpeg", SECOND, BYTES, 1).probeExecutable())
            .isEqualTo("/opt/ffmpeg/bin/ffprobe");
        assertThat(with(FFMPEG, SECOND, BYTES, 1).probeExecutable()).isEqualTo("ffprobe");
        assertThat(with("/usr/bin/custom-encoder", SECOND, BYTES, 1).probeExecutable()).isEqualTo("/usr/bin/ffprobe");
    }

    @Test
    void shouldRefuseValuesThatCouldNotRun() {

        // Act / Assert
        assertThatThrownBy(() -> with(" ", SECOND, BYTES, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> with("-i", SECOND, BYTES, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> with(FFMPEG, Duration.ZERO, BYTES, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> with(FFMPEG, SECOND, 0, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> with(FFMPEG, SECOND, BYTES, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldDefaultToTheDocumentedLimits() {

        // Act
        final FfmpegAudioOptions defaults = FfmpegAudioOptions.defaults();

        // Assert
        assertThat(defaults).returns(FFMPEG, FfmpegAudioOptions::executable)
            .returns(Duration.ofHours(DEFAULT_HOURS), FfmpegAudioOptions::maxDuration)
            .returns(FfmpegAudioOptions.DEFAULT_MAX_OUTPUT_BYTES, FfmpegAudioOptions::maxOutputBytes)
            .returns(FfmpegAudioOptions.DEFAULT_THREADS, FfmpegAudioOptions::threads);
    }
}
