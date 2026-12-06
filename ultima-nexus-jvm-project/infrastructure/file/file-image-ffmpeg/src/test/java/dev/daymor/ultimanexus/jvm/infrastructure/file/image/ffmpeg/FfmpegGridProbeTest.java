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

package dev.daymor.ultimanexus.jvm.infrastructure.file.image.ffmpeg;

import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FfmpegGridProbe} and the ffprobe it runs: a tiled image's declared picture is read
 * from its headers, fenced like the rendering, before anything is decoded.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegGridProbeTest {

    /** The rendering timeout. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** The larger of the two declared pictures: 8000 × 6000. */
    private static final long LARGEST = 48_000_000L;

    /** The pixel bound. */
    private static final long MAX_PIXELS = 40_000_000L;

    @Test
    void shouldReadTheLargestDeclaredPicture() {

        assertThat(FfmpegGridProbe
            .largestCanvas("coded_width=512\ncoded_height=256\ncoded_width=8000\n" + "coded_height=6000\n"))
            .isEqualTo(LARGEST);
    }

    @Test
    void shouldReadNothingFromAnUntiledImage() {

        assertThat(FfmpegGridProbe.largestCanvas("")).isZero();
    }

    @Test
    void shouldFenceTheProbeLikeTheRendering() {

        final Path source = Path.of("work", "source");

        assertThat(FfmpegGridProbe.command(new FfmpegOptions("/opt/ffmpeg/bin/ffmpeg", TIMEOUT, MAX_PIXELS), source))
            .startsWith("/opt/ffmpeg/bin/ffprobe")
            .containsSubsequence("-protocol_whitelist", "file", "-format_whitelist",
                FfmpegRenditionCommand.IMAGE_DEMUXERS)
            .endsWith(source.toString());
    }

    @Test
    void shouldRunTheFfprobeInstalledBesideTheFfmpeg() {

        assertThat(new FfmpegOptions("ffmpeg", TIMEOUT, MAX_PIXELS).probeExecutable()).isEqualTo("ffprobe");
        assertThat(new FfmpegOptions("/usr/bin/ffmpeg-8", TIMEOUT, MAX_PIXELS).probeExecutable())
            .isEqualTo("/usr/bin/ffprobe-8");
        assertThat(new FfmpegOptions("/opt/media/encoder", TIMEOUT, MAX_PIXELS).probeExecutable())
            .isEqualTo("/opt/media/ffprobe");
    }
}
