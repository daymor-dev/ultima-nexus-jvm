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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ImageRenditionSpec}: the variant names a rendition set promises, and the sets it
 * refuses because they could not be rendered or read back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionSpecTest {

    /** The square aspect. */
    private static final String SQUARE = "1:1";

    /** A quality within range. */
    private static final int QUALITY = 82;

    /** The small rendition size. */
    private static final int SMALL = 144;

    /** The large rendition size. */
    private static final int LARGE = 512;

    /** A quality past the highest. */
    private static final int TOO_HIGH_QUALITY = 101;

    /** The width term of a wide ratio. */
    private static final int WIDE_WIDTH = 16;

    /** The height term of a wide ratio. */
    private static final int WIDE_HEIGHT = 9;

    @Test
    void shouldNameEveryRenditionBySizeAndExtensionInDeclaredOrder() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, LARGE, SMALL);

        // Act
        final List<String> variants = spec.variants();

        // Assert
        assertThat(variants).containsExactly("512.webp", "144.webp");
    }

    @Test
    void shouldNameTheVariantWithTheFormatExtensionWhenTheFormatIsJpeg() {

        // Arrange
        final ImageRenditionSpec spec = ImageRenditionSpec.of(SQUARE, ImageFormat.JPEG, QUALITY, SMALL);

        // Act
        final String variant = spec.variant(SMALL);

        // Assert
        assertThat(variant).isEqualTo("144.jpg");
    }

    @Test
    void shouldKeepTheSourceShapeWhenNoAspectIsWritten() {

        // Arrange / Act
        final ImageRenditionSpec spec = ImageRenditionSpec.of("", ImageFormat.PNG, QUALITY, SMALL);

        // Assert
        assertThat(spec.keepsAspect()).isTrue();
    }

    @Test
    void shouldReadTheAspectWhenOneIsWritten() {

        // Arrange / Act
        final ImageRenditionSpec spec = ImageRenditionSpec.of("16:9", ImageFormat.WEBP, QUALITY, SMALL);

        // Assert
        assertThat(spec.aspect()).isEqualTo(new AspectRatio(WIDE_WIDTH, WIDE_HEIGHT));
    }

    @Test
    void shouldRefuseAnEmptySetOfSizes() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("at least one size");
    }

    @Test
    void shouldRefuseSizesThatAreNotPositive() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, 0))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("positive");
    }

    @Test
    void shouldRefuseSizesListedTwiceBecauseTheirVariantsWouldCollide() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, QUALITY, SMALL, SMALL))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("listed twice");
    }

    @Test
    void shouldRefuseQualityOutsideItsRange() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> ImageRenditionSpec.of(SQUARE, ImageFormat.WEBP, TOO_HIGH_QUALITY, SMALL))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("quality");
    }

    @Test
    void shouldRefuseMalformedAspect() {

        // Arrange / Act / Assert
        assertThatThrownBy(() -> ImageRenditionSpec.of("square", ImageFormat.WEBP, QUALITY, SMALL))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("width:height");
    }
}
