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

package dev.daymor.ultimanexus.jvm.annotation;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ImageFormat}: the extension and media type each format carries, and the rule
 * naming a rendition, which every consumer of a variant relies on.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageFormatTest {

    /** A rendition size. */
    private static final int SIZE = 144;

    @Test
    void shouldNameTheRenditionBySizeAndExtension() {

        // Arrange / Act
        final List<String> names = Arrays.stream(ImageFormat.values()).map(format -> format.variantName(SIZE)).toList();

        // Assert
        assertThat(names).containsExactly("144.webp", "144.jpg", "144.png", "144.avif");
    }

    @Test
    void shouldServeEachFormatAsItsImageMediaType() {

        // Arrange / Act
        final List<String> types = Arrays.stream(ImageFormat.values()).map(ImageFormat::mediaType).toList();

        // Assert
        assertThat(types).containsExactly("image/webp", "image/jpeg", "image/png", "image/avif");
    }

    @Test
    void shouldKeepTheExtensionWithoutItsDot() {

        // Arrange / Act
        final String extension = ImageFormat.JPEG.extension();

        // Assert
        assertThat(extension).isEqualTo("jpg");
    }
}
