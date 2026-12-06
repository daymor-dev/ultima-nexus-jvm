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

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving {@link FfmpegImageRenditions} honours the declared quality, against the real ffmpeg.
 *
 * <p>
 * Each lossy format maps the one declared quality onto its own encoder setting — a WebP quality, a JPEG
 * quantiser scale, an AV1 rate factor. A mapping that runs the wrong way, or not at all, still writes a
 * valid image, so the only visible proof is the byte count: the same picture at a lower quality must come
 * out smaller.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg,</strong> found as {@link FfmpegPrecondition} describes.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegRenditionQualityIT {

    /** The committed tiled HEIC photograph, detailed enough for the quality to show. */
    private static final String PHOTOGRAPH = "/images/tiled.heic";

    /** A quality low enough that every lossy encoder visibly discards detail. */
    private static final int LOW_QUALITY = 10;

    /** A quality high enough that every lossy encoder keeps nearly all detail. */
    private static final int HIGH_QUALITY = 95;

    /** A rendition width large enough for the quality to show in the byte count. */
    private static final int DETAILED = 256;

    /** The renderer under test, with the default options and the ffmpeg this host provides. */
    private static FfmpegImageRenditions renditions;

    @BeforeAll
    static void requireFfmpeg() {

        final String executable = FfmpegPrecondition.requireFfmpeg();
        renditions = new FfmpegImageRenditions(
            new FfmpegOptions(executable, FfmpegOptions.DEFAULT_TIMEOUT, FfmpegOptions.DEFAULT_MAX_PIXELS));
    }

    @ParameterizedTest
    @EnumSource(value = ImageFormat.class, names = {
        "WEBP", "JPEG", "AVIF"
    })
    void shouldWriteSmallerRenditionWhenTheQualityIsLower(final ImageFormat format) {

        // Act
        final int low = sizeAt(format, LOW_QUALITY);
        final int high = sizeAt(format, HIGH_QUALITY);

        // Assert
        assertThat(low).as("bytes at quality %d against %d", LOW_QUALITY, HIGH_QUALITY).isLessThan(high);
    }

    private static int sizeAt(final ImageFormat format, final int quality) {

        final UploadedFile photograph = UploadedFile.ofBytes("tiled.heic", "image/heic", read());

        return renditions.render(photograph, ImageRenditionSpec.of("", format, quality, DETAILED))
            .getFirst()
            .content().length;
    }

    private static byte[] read() {

        try (InputStream content = FfmpegRenditionQualityIT.class.getResourceAsStream(PHOTOGRAPH)) {

            return Objects.requireNonNull(content, PHOTOGRAPH).readAllBytes();
        } catch (final IOException failure) {

            throw new UncheckedIOException(failure);
        }
    }
}
