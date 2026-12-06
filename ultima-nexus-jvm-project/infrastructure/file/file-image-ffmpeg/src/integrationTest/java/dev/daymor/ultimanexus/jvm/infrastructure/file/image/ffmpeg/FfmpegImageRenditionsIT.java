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
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionSpec;
import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.file.image.ImageDimensions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Integration tests for {@link FfmpegImageRenditions} against the real ffmpeg and committed images.
 *
 * <p>
 * The renderer is a thin driver over ffmpeg, so a test with the process replaced would prove only that
 * the driver builds the command it builds. Each rendition is measured from its own header rather than
 * checked for being non-empty: a command producing a 144 × 96 image, or keeping the left of a landscape
 * picture instead of its centre, would still produce bytes.
 * </p>
 *
 * <p>
 * <strong>Needs ffmpeg.</strong> The one named by {@code ULTIMA_NEXUS_FILE_IMAGE_FFMPEG_EXECUTABLE} — the
 * variable a Spring Boot application reads {@code ultima-nexus.file.image.ffmpeg.executable} from — or else
 * {@code ffmpeg} on the {@code PATH}. When it cannot be started every test fails, naming what was looked
 * for, rather than being skipped: see {@link FfmpegPrecondition}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FfmpegImageRenditionsIT {

    /** The committed 64 × 48 PNG. */
    private static final String LANDSCAPE_PNG = "/images/landscape.png";

    /** The committed 48 × 64 JPEG. */
    private static final String PORTRAIT_JPEG = "/images/portrait.jpg";

    /**
     * The committed tiled HEIC: two 256 × 256 HEVC tiles in a 2 × 1 grid, a 512 × 256 picture — the way recent
     * phones store a photograph. A decoder that reads one tile instead of the grid renders a square.
     */
    private static final String TILED_HEIC = "/images/tiled.heic";

    /** The rendition height of the tiled picture at {@link #LARGE}: half its width, as the grid is 2:1. */
    private static final int TILED_HEIGHT = 40;

    /** A bound each 65 536-pixel tile passes and the 131 072-pixel assembled picture does not. */
    private static final long TILE_BOUND = 100_000L;

    /** The media type a phone uploads a HEIC photograph as. */
    private static final String HEIC_TYPE = "image/heic";

    /** The committed 300 × 200 HEIC, written by libheif (ffmpeg has no HEIF writer). */
    private static final String BANDS_HEIC = "/images/bands.heic";

    /** The committed 40 × 30 AVIF. */
    private static final String LANDSCAPE_AVIF = "/images/landscape.avif";

    /** The WebP media type. */
    private static final String WEBP_TYPE = "image/webp";

    /** The PNG media type. */
    private static final String PNG_TYPE = "image/png";

    /** The square aspect. */
    private static final String SQUARE_ASPECT = "1:1";

    /** The quality every spec declares. */
    private static final int QUALITY = 82;

    /** A rendition smaller than every fixture. */
    private static final int SMALL = 16;

    /** A rendition larger than every fixture, so it is enlarged. */
    private static final int LARGE = 80;

    /** A middle size. */
    private static final int MIDDLE = 32;

    /** The width of a 48 × 64 portrait whose height is {@link #MIDDLE}. */
    private static final int PORTRAIT_WIDTH = 24;

    /** The height of a 16:9 rendition whose width is {@link #MIDDLE}. */
    private static final int WIDE_HEIGHT = 18;

    /** A pixel bound far below every fixture. */
    private static final long TINY_BOUND = 100L;

    /** The renderer under test, with the default options and the ffmpeg this host provides. */
    private static FfmpegImageRenditions renditions;

    /** The ffmpeg this host provides. */
    private static String executable;

    @BeforeAll
    static void requireFfmpeg() {

        executable = FfmpegPrecondition.requireFfmpeg();
        renditions = new FfmpegImageRenditions(options(FfmpegOptions.DEFAULT_MAX_PIXELS));
    }

    @Test
    void shouldRenderEverySizeAsCentredSquareWhenTheSourceIsLandscapePng() {

        // Act
        final List<DerivedFile> rendered = renditions.render(upload(LANDSCAPE_PNG, PNG_TYPE),
            ImageRenditionSpec.of(SQUARE_ASPECT, ImageFormat.WEBP, QUALITY, SMALL, LARGE));

        // Assert
        assertThat(rendered)
            .extracting(DerivedFile::name, DerivedFile::contentType, FfmpegImageRenditionsIT::dimensionsOf)
            .containsExactly(tuple("16.webp", WEBP_TYPE, square(SMALL)), tuple("80.webp", WEBP_TYPE, square(LARGE)));
    }

    @Test
    void shouldKeepThePortraitShapeWhenNoAspectIsDeclared() {

        // Act
        final List<DerivedFile> rendered = renditions.render(upload(PORTRAIT_JPEG, "image/jpeg"),
            ImageRenditionSpec.of("", ImageFormat.JPEG, QUALITY, MIDDLE));

        // Assert
        assertThat(dimensionsOf(rendered.getFirst())).isEqualTo(new ImageDimensions(PORTRAIT_WIDTH, MIDDLE));
    }

    @Test
    void shouldCropToWideShapeWhenTheAspectIsWide() {

        // Act
        final List<DerivedFile> rendered = renditions.render(upload(LANDSCAPE_PNG, PNG_TYPE),
            ImageRenditionSpec.of("16:9", ImageFormat.PNG, QUALITY, MIDDLE));

        // Assert
        assertThat(dimensionsOf(rendered.getFirst())).isEqualTo(new ImageDimensions(MIDDLE, WIDE_HEIGHT));
    }

    @Test
    void shouldReadAnAvifUploadAndWriteAnAvifRendition() {

        // Act
        final List<DerivedFile> rendered = renditions.render(upload(LANDSCAPE_AVIF, "image/avif"),
            ImageRenditionSpec.of(SQUARE_ASPECT, ImageFormat.AVIF, QUALITY, SMALL));

        // Assert
        assertThat(rendered).singleElement()
            .returns("16.avif", DerivedFile::name)
            .extracting(FfmpegImageRenditionsIT::dimensionsOf)
            .isEqualTo(square(SMALL));
    }

    @Test
    void shouldReadHeicUploadAsPhonesSendIt() {

        // Act — HEIC (HEVC in HEIF) is what an iPhone uploads; ffmpeg reads it from 8.0 on.
        final List<DerivedFile> rendered = renditions.render(upload(BANDS_HEIC, HEIC_TYPE),
            ImageRenditionSpec.of(SQUARE_ASPECT, ImageFormat.WEBP, QUALITY, SMALL));

        // Assert
        assertThat(rendered).singleElement()
            .returns(WEBP_TYPE, DerivedFile::contentType)
            .extracting(FfmpegImageRenditionsIT::dimensionsOf)
            .isEqualTo(square(SMALL));
    }

    @Test
    void shouldAssembleTheTilesOfTiledHeicBeforeRendering() {

        // Act
        final List<DerivedFile> rendered = renditions.render(upload(TILED_HEIC, HEIC_TYPE),
            ImageRenditionSpec.of("", ImageFormat.WEBP, QUALITY, LARGE));

        // Assert — the whole 2:1 grid, not one square tile.
        assertThat(rendered).singleElement()
            .extracting(FfmpegImageRenditionsIT::dimensionsOf)
            .isEqualTo(new ImageDimensions(LARGE, TILED_HEIGHT));
    }

    // The pixel bound ffmpeg applies is per decoded frame, so each tile would pass it; the assembled picture is
    // what must stay within it.
    @Test
    void shouldRefuseTiledImageWhosePictureIsPastThePixelBound() {

        // Arrange
        final FfmpegImageRenditions bounded = new FfmpegImageRenditions(options(TILE_BOUND));
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE_ASPECT, ImageFormat.WEBP, QUALITY, SMALL);

        // Act / Assert
        assertThatThrownBy(() -> bounded.render(upload(TILED_HEIC, HEIC_TYPE), spec))
            .isInstanceOf(UnsupportedFileTypeException.class)
            .cause()
            .hasMessageContaining("tiles assemble into 131072 pixels");
    }

    @Test
    void shouldRefuseBytesThatAreNotAnImage() {

        // Arrange
        final UploadedFile text = bytes("not an image, only text");

        // Act / Assert
        assertRefused(renditions, text);
    }

    /**
     * A playlist is the classic way to make ffmpeg open a server's own files and draw them into its output. It
     * must be refused before it is parsed, whatever it claims to be.
     */
    @Test
    void shouldRefusePlaylistPretendingToBeAnImage() {

        // Arrange
        final UploadedFile playlist = bytes("#EXTM3U\n#EXTINF:1,\nfile:///etc/passwd\n");

        // Act / Assert
        assertRefused(renditions, playlist);
    }

    @Test
    void shouldRefuseTruncatedPng() {

        // Arrange
        final byte[] whole = read(LANDSCAPE_PNG);
        final UploadedFile truncated
            = UploadedFile.ofBytes("cut.png", PNG_TYPE, Arrays.copyOf(whole, whole.length / 2));

        // Act / Assert
        assertRefused(renditions, truncated);
    }

    @Test
    void shouldRefuseAnImageLargerThanThePixelBoundBeforeDecodingIt() {

        // Arrange
        final FfmpegImageRenditions bounded = new FfmpegImageRenditions(options(TINY_BOUND));

        // Act / Assert
        assertRefused(bounded, upload(LANDSCAPE_PNG, PNG_TYPE));
    }

    private static void assertRefused(final FfmpegImageRenditions renderer, final UploadedFile upload) {

        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE_ASPECT, ImageFormat.WEBP, QUALITY, SMALL);

        assertThatThrownBy(() -> renderer.render(upload, spec)).isInstanceOf(UnsupportedFileTypeException.class)
            .cause()
            .hasMessageContaining(executable);
    }

    private static FfmpegOptions options(final long maxPixels) {

        return new FfmpegOptions(executable, FfmpegOptions.DEFAULT_TIMEOUT, maxPixels);
    }

    private static ImageDimensions dimensionsOf(final DerivedFile file) {

        return ImageDimensions.of(file.content());
    }

    private static ImageDimensions square(final int side) {

        return new ImageDimensions(side, side);
    }

    private static UploadedFile upload(final String resource, final String contentType) {

        return UploadedFile.ofBytes(resource.substring(resource.lastIndexOf('/') + 1), contentType, read(resource));
    }

    private static UploadedFile bytes(final String text) {

        return UploadedFile.ofBytes("upload.png", PNG_TYPE, text.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] read(final String resource) {

        try (InputStream content = FfmpegImageRenditionsIT.class.getResourceAsStream(resource)) {

            return Objects.requireNonNull(content, resource).readAllBytes();
        } catch (final IOException failure) {

            throw new UncheckedIOException(failure);
        }
    }
}
