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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ImageRenditions}: its declared defaults, which the processor reads as absent and
 * must reproduce, and where it may be written.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionsTest {

    @Test
    void shouldKeepTheSourceShapeWhenNoAspectIsDeclared() throws NoSuchMethodException {

        // Arrange / Act
        final Object aspect = ImageRenditions.class.getMethod("aspect").getDefaultValue();

        // Assert
        assertThat(aspect).isEqualTo("");
    }

    @Test
    void shouldEncodeWebpAtTheDefaultQualityWhenNothingIsDeclared() throws NoSuchMethodException {

        // Arrange / Act
        final Object format = ImageRenditions.class.getMethod("format").getDefaultValue();
        final Object quality = ImageRenditions.class.getMethod("quality").getDefaultValue();

        // Assert
        assertThat(new Object[] {
            format, quality
        }).containsExactly(ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY);
    }

    @Test
    void shouldDeclareNoRenditionWhenStoreFileLeavesImageUnset() throws NoSuchMethodException {

        // Arrange / Act
        final ImageRenditions image = (ImageRenditions) StoreFile.class.getMethod("image").getDefaultValue();

        // Assert
        assertThat(image.sizes()).isEmpty();
    }

    @Test
    void shouldBeWritableOnlyAsTheMemberOfAnotherAnnotation() {

        // Arrange / Act
        final Target target = ImageRenditions.class.getAnnotation(Target.class);

        // Assert
        assertThat(target.value()).isEmpty();
    }

    @Test
    void shouldHaveClassRetention() {

        // Arrange / Act
        final Retention retention = ImageRenditions.class.getAnnotation(Retention.class);

        // Assert
        assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
    }

    @Test
    void shouldAcceptWholeNumberRatiosOnlyWhenMatchingTheAspectPattern() {

        // Arrange / Act
        final boolean square = "1:1".matches(ImageRenditions.ASPECT_PATTERN);
        final boolean wide = "16:9".matches(ImageRenditions.ASPECT_PATTERN);
        final boolean decimal = "1.5:1".matches(ImageRenditions.ASPECT_PATTERN);
        final boolean zero = "0:1".matches(ImageRenditions.ASPECT_PATTERN);

        // Assert
        assertThat(new boolean[] {
            square, wide, decimal, zero
        }).containsExactly(true, true, false, false);
    }
}
