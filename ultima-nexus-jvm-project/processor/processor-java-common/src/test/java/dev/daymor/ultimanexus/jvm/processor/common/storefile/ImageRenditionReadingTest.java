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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies how {@code @StoreFile(image = @ImageRenditions(…))} is read: every member as written, the
 * annotation's own defaults for the unwritten ones, and no renditions at all when {@code image} is not
 * written.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionReadingTest {

    /** The qualified name of {@code @StoreFile}. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the Java compiler generates when {@code @StoreFile} is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The qualified name of {@code @ImageRenditions}. */
    private static final String IMAGE_RENDITIONS_FQN = "dev.daymor.ultimanexus.jvm.annotation.ImageRenditions";

    /** The {@code name} attribute. */
    private static final String NAME = "name";

    /** The {@code sizes} attribute. */
    private static final String SIZES = "sizes";

    /** The uploaded source attachment. */
    private static final String COVER = "cover";

    /** The derived rendition attachment. */
    private static final String RENDITION = "coverRendition";

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** A quality other than the default. */
    private static final int QUALITY = 70;

    /** A wide aspect. */
    private static final String WIDE = "16:9";

    /** The {@code derivedFrom} attribute. */
    private static final String DERIVED_FROM = "derivedFrom";

    /** The identifier property every probe type declares. */
    private static final List<String> ID = List.of("id");

    @Test
    void shouldReadEveryWrittenMember() {

        // Arrange
        final FakeSourceAnnotation image = FakeSourceAnnotation.of(IMAGE_RENDITIONS_FQN)
            .with("aspect", WIDE)
            .with(SIZES, List.of(LARGE, SMALL))
            .with("format", "JPEG")
            .with("quality", QUALITY);

        // Act
        final AttachmentRole role = renditionRole(image);

        // Assert
        assertThat(role).isEqualTo(AttachmentRole.imageRenditions(COVER,
            ImageRenditionConfig.of(WIDE, List.of(LARGE, SMALL), ImageFormat.JPEG, QUALITY)));
    }

    @Test
    void shouldApplyTheAnnotationDefaultsWhenOnlySizesAreWritten() {

        // Arrange
        final FakeSourceAnnotation image = FakeSourceAnnotation.of(IMAGE_RENDITIONS_FQN).with(SIZES, List.of(SMALL));

        // Act
        final ImageRenditionConfig read = renditionRole(image).image();

        // Assert
        assertThat(read)
            .isEqualTo(ImageRenditionConfig.of("", List.of(SMALL), ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY));
    }

    @Test
    void shouldNameEachRenditionBySizeAndExtension() {

        // Arrange
        final FakeSourceAnnotation image
            = FakeSourceAnnotation.of(IMAGE_RENDITIONS_FQN).with(SIZES, List.of(SMALL, LARGE));

        // Act
        final List<String> variants = renditionRole(image).image().variants();

        // Assert
        assertThat(variants).containsExactly("144.webp", "512.webp");
    }

    @Test
    void shouldDeclareNoRenditionsWhenImageIsNotWritten() {

        // Arrange
        final FakeSourceType type = track(FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, RENDITION)
            .with(DERIVED_FROM, COVER)
            .with("derivation", "com.example.CoverRenditions"));

        // Act
        final AttachmentRole role = SourceStoreFileConfigReader.readAll(type).named(RENDITION).orElseThrow().role();

        // Assert
        assertThat(role.isImageRenditions()).isFalse();
    }

    @Test
    void shouldReadEveryDeclarationWhenTheLanguageReportsRepeatedAnnotationsOneByOne() {

        // Arrange
        final FakeSourceType type = FakeSourceType.of("com.example.Album", SourceShape.RECORD, ID, List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, COVER))
            .withAnnotation(renditionDeclaration(FakeSourceAnnotation.of(IMAGE_RENDITIONS_FQN).with(SIZES, SMALL)));

        // Act
        final StoreFileConfigs read = SourceStoreFileConfigReader.readAll(type);

        // Assert
        assertThat(read).extracting(StoreFileConfig::name).containsExactly(COVER, RENDITION);
    }

    private static AttachmentRole renditionRole(final FakeSourceAnnotation image) {

        return SourceStoreFileConfigReader.readAll(track(renditionDeclaration(image)))
            .named(RENDITION)
            .orElseThrow()
            .role();
    }

    private static FakeSourceAnnotation renditionDeclaration(final FakeSourceAnnotation image) {

        return FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME, RENDITION)
            .with(DERIVED_FROM, COVER)
            .with("image", image);
    }

    private static FakeSourceType track(final FakeSourceAnnotation rendition) {

        return FakeSourceType.of("com.example.Track", SourceShape.RECORD, ID, List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
                .with("value", List.of(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, COVER), rendition)));
    }
}
