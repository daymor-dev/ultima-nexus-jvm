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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the rules {@link AttachmentShapePrecondition} applies to
 * {@code @StoreFile(image = @ImageRenditions(…))}, one rejection per rule.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionRulesTest {

    /** The qualified name of {@code @StoreFile}. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when {@code @StoreFile} is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The qualified name of {@code @ImageRenditions}. */
    private static final String IMAGE_RENDITIONS_FQN = "dev.daymor.ultimanexus.jvm.annotation.ImageRenditions";

    /** The {@code name} attribute. */
    private static final String NAME = "name";

    /** The {@code sizes} attribute. */
    private static final String SIZE_LIST = "sizes";

    /** The {@code contentTypes} attribute. */
    private static final String CONTENT_TYPES = "contentTypes";

    /** The {@code derivedFrom} attribute. */
    private static final String DERIVED_FROM = "derivedFrom";

    /** The uploaded photo attachment. */
    private static final String PHOTO_NAME = "photo";

    /** The rendition attachment. */
    private static final String THUMBNAIL_NAME = "thumbnail";

    /** The {@code image} attribute. */
    private static final String IMAGE = "image";

    /** A raster type. */
    private static final String PNG_TYPE = "image/png";

    /** A drawing, which cannot be rendered as a raster image. */
    private static final String SVG_TYPE = "image/svg+xml";

    /** Every image subtype, drawings included. */
    private static final String ANY_IMAGE_TYPE = "image/*";

    /** The raster types a well-formed photo accepts. */
    private static final List<String> RASTER_TYPES = List.of(PNG_TYPE, "image/jpeg");

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    @Test
    void shouldAcceptRenditionsOfRasterSourceHoldingOneBoundedFile() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean ok
            = AttachmentShapePrecondition.check(member(photo(RASTER_TYPES), thumbnail(sizes())), environment);

        // Assert
        assertThat(List.of(ok, environment.recorded().errors().isEmpty())).containsOnly(true);
    }

    @Test
    void shouldRejectRenditionsTogetherWithDerivation() {

        // Act
        final List<String> errors
            = errorsOf(photo(RASTER_TYPES), thumbnail(sizes()).with("derivation", "com.example.Thumbnails"));

        // Assert
        assertThat(errors).singleElement().asString().contains("also names a derivation");
    }

    @Test
    void shouldRejectRenditionsWithoutSource() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES),
            FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, THUMBNAIL_NAME).with(IMAGE, sizes()));

        // Assert
        assertThat(errors).singleElement().asString().contains("not derived from anything");
    }

    @Test
    void shouldRejectSourceAcceptingDrawings() {

        // Act
        final List<String> errors = errorsOf(photo(List.of(PNG_TYPE, SVG_TYPE)), thumbnail(sizes()));

        // Assert
        assertThat(errors).singleElement().asString().contains(SVG_TYPE).contains("raster images only");
    }

    @Test
    void shouldRejectSourceAcceptingEveryImageSubtype() {

        // Act
        final List<String> errors = errorsOf(photo(List.of(ANY_IMAGE_TYPE)), thumbnail(sizes()));

        // Assert
        assertThat(errors).singleElement().asString().contains(ANY_IMAGE_TYPE);
    }

    @Test
    void shouldRejectSourceAcceptingAnyContentType() {

        // Act
        final List<String> errors = errorsOf(photo(List.of()), thumbnail(sizes()));

        // Assert
        assertThat(errors).singleElement().asString().contains("any content type");
    }

    @Test
    void shouldRejectRenditionsWithoutSize() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES), thumbnail(sizes(List.of())));

        // Assert
        assertThat(errors).singleElement().asString().contains("without a size");
    }

    @Test
    void shouldRejectSizesThatAreNotPositive() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES), thumbnail(sizes(List.of(SMALL, 0))));

        // Assert
        assertThat(errors).singleElement().asString().contains("not a positive number of pixels");
    }

    @Test
    void shouldRejectSizeListedTwice() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES), thumbnail(sizes(List.of(SMALL, LARGE, SMALL))));

        // Assert
        assertThat(errors).singleElement().asString().contains("more than once").contains("144.webp");
    }

    @Test
    void shouldRejectMalformedAspect() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES), thumbnail(sizes().with("aspect", "square")));

        // Assert
        assertThat(errors).singleElement().asString().contains("\"square\"").contains("width:height");
    }

    @Test
    void shouldNotAskForDerivationWhenImageRenditionsAreDeclared() {

        // Act
        final List<String> errors = errorsOf(photo(RASTER_TYPES), thumbnail(sizes()));

        // Assert
        assertThat(errors).isEmpty();
    }

    private static List<String> errorsOf(final FakeSourceAnnotation... declarations) {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        AttachmentShapePrecondition.check(member(declarations), environment);

        return environment.recorded().errors();
    }

    private static FakeSourceAnnotation photo(final List<String> contentTypes) {

        return FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, PHOTO_NAME)
            .with(CONTENT_TYPES, contentTypes)
            .with("maxSize", "5MB")
            .with("single", true);
    }

    private static FakeSourceAnnotation thumbnail(final FakeSourceAnnotation image) {

        return FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, THUMBNAIL_NAME)
            .with(DERIVED_FROM, PHOTO_NAME)
            .with(IMAGE, image);
    }

    private static FakeSourceAnnotation sizes() {

        return sizes(List.of(SMALL, LARGE));
    }

    private static FakeSourceAnnotation sizes(final List<Integer> sizes) {

        return FakeSourceAnnotation.of(IMAGE_RENDITIONS_FQN).with(SIZE_LIST, sizes);
    }

    private static FakeSourceType member(final FakeSourceAnnotation... declarations) {

        return FakeSourceType.of("com.example.Member", SourceShape.RECORD, List.of("id"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN).with("value", List.of(declarations)));
    }
}
