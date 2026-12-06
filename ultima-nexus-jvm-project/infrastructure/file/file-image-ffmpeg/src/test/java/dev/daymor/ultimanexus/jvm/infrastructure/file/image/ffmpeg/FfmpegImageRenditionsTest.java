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

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for how {@link FfmpegImageRenditions} and {@link FfmpegOptions} answer a deployment that
 * cannot render at all.
 *
 * <p>
 * A host without ffmpeg is the deployment's fault, not the upload's: it must never be answered as an
 * unsupported image, or every upload would be refused with {@code 415} and nobody would look at the
 * server. What the real ffmpeg does with real images is proven by {@code FfmpegImageRenditionsIT}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegImageRenditionsTest {

    /** How long the missing ffmpeg is given; it never starts. */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    /** A pixel bound. */
    private static final long MAX_PIXELS = 1_000_000L;

    /** A rendition size. */
    private static final int SIZE = 16;

    /** A quality. */
    private static final int QUALITY = 80;

    /** The documented default timeout, in seconds. */
    private static final int DEFAULT_TIMEOUT_SECONDS = 30;

    /** The documented default pixel bound, one hundred megapixels. */
    private static final long HUNDRED_MEGAPIXELS = 100_000_000L;

    /** Where the missing ffmpeg is looked for. */
    @TempDir
    private Path scratch;

    @Test
    void shouldReportMissingFfmpegAsTheDeploymentsFaultNamingTheExecutable() {

        // Arrange
        final String missing = scratch.resolve("no-such-ffmpeg").toString();
        final FfmpegImageRenditions renditions
            = new FfmpegImageRenditions(new FfmpegOptions(missing, TIMEOUT, MAX_PIXELS));
        final UploadedFile upload
            = UploadedFile.ofBytes("cover.png", "image/png", "not rendered".getBytes(StandardCharsets.UTF_8));
        final ImageRenditionSpec spec = ImageRenditionSpec.of("1:1", ImageFormat.WEBP, QUALITY, SIZE);

        // Act / Assert
        assertThatThrownBy(() -> renditions.render(upload, spec)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(missing)
            .hasMessageContaining("ffmpeg 8");
    }

    @Test
    void shouldRunTheFfmpegOnThePathForOneHundredMegapixelsWithinThirtySecondsByDefault() {

        // Arrange / Act
        final FfmpegOptions defaults = FfmpegOptions.defaults();

        // Assert
        assertThat(defaults)
            .isEqualTo(new FfmpegOptions("ffmpeg", Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS), HUNDRED_MEGAPIXELS));
    }

    @Test
    void shouldRefuseBlankExecutable() {

        // Act / Assert
        assertThatThrownBy(() -> new FfmpegOptions(" ", TIMEOUT, MAX_PIXELS))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseTimeoutThatIsNotPositive() {

        // Act / Assert
        assertThatThrownBy(() -> new FfmpegOptions(FfmpegOptions.DEFAULT_EXECUTABLE, Duration.ZERO, MAX_PIXELS))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefusePixelBoundFfmpegCannotTake() {

        // Act / Assert
        assertThatThrownBy(() -> new FfmpegOptions(FfmpegOptions.DEFAULT_EXECUTABLE, TIMEOUT, Integer.MAX_VALUE + 1L))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
