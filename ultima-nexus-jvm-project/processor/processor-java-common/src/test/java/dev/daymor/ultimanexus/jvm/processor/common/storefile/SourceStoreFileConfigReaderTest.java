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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @StoreFile} reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceStoreFileConfigReaderTest {

    /** The qualified name of the annotation under test. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when the annotation is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The name of the audio attachment in the repeated probes. */
    private static final String AUDIO = "audio";

    /** The name of the artwork attachment in the repeated probes. */
    private static final String ARTWORK = "artwork";

    /** The {@code maxSize} attribute name. */
    private static final String MAX_SIZE_ATTR = "maxSize";

    /** The {@code contentTypes} attribute name. */
    private static final String CONTENT_TYPES_ATTR = "contentTypes";

    /** The {@code name} attribute name. */
    private static final String NAME_ATTR = "name";

    /** The container's single attribute, holding the repeated declarations. */
    private static final String VALUE_ATTR = "value";

    /** The audio attachment's size limit in the repeated probes. */
    private static final String AUDIO_MAX_SIZE = "200MB";

    /** The qualified name of the type used by the probes. */
    private static final String DOCUMENT_FQN = "com.example.Document";

    /** The {@code bucket} attribute name. */
    private static final String BUCKET_ATTR = "bucket";

    /** The bucket the attribute probe writes. */
    private static final String BUCKET = "invoices";

    /** The size limit the attribute probe writes. */
    private static final String MAX_SIZE = "10MB";

    /** The first content type the attribute probe writes. */
    private static final String PDF_TYPE = "application/pdf";

    /** The second content type the attribute probe writes. */
    private static final String PNG_TYPE = "image/png";

    private static FakeSourceType document() {

        return FakeSourceType.of(DOCUMENT_FQN, SourceShape.RECORD, List.of("id"), List.of());
    }

    @Test
    @DisplayName("Should report disabled when the annotation is absent")
    void shouldReportDisabledWhenAnnotationAbsent() {

        // Arrange
        final FakeSourceType type = document();

        // Act
        final StoreFileConfig result = SourceStoreFileConfigReader.read(type);

        // Assert
        assertThat(result.enabled()).isFalse();
    }

    @Test
    @DisplayName("Should enable storage with empty defaults when no attribute is written")
    void shouldEnableWithEmptyDefaultsWhenNoAttributeWritten() {

        // Arrange
        final FakeSourceType type = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN));

        // Act
        final StoreFileConfig result = SourceStoreFileConfigReader.read(type);

        // Assert
        assertThat(result.enabled()).isTrue();
        assertThat(result.bucket()).isEmpty();
        assertThat(result.maxSize()).isEmpty();
        assertThat(result.contentTypes()).isEmpty();
    }

    @Test
    @DisplayName("Should read every written attribute")
    void shouldReadEveryWrittenAttribute() {

        // Arrange
        final FakeSourceType type = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(BUCKET_ATTR, BUCKET)
            .with(MAX_SIZE_ATTR, MAX_SIZE)
            .with(CONTENT_TYPES_ATTR, List.of(PDF_TYPE, PNG_TYPE)));

        // Act
        final StoreFileConfig result = SourceStoreFileConfigReader.read(type);

        // Assert
        assertThat(result.bucket()).isEqualTo(BUCKET);
        assertThat(result.maxSize()).isEqualTo(MAX_SIZE);
        assertThat(result.contentTypes()).containsExactly(PDF_TYPE, PNG_TYPE);
    }

    @Test
    @DisplayName("Should tolerate an unknown attribute for forward compatibility")
    void shouldTolerateUnknownAttributeForForwardCompatibility() {

        // Arrange
        final FakeSourceType type = document()
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(BUCKET_ATTR, BUCKET).with("futureFlag", "on"));

        // Act
        final StoreFileConfig result = SourceStoreFileConfigReader.read(type);

        // Assert
        assertThat(result.enabled()).isTrue();
        assertThat(result.bucket()).isEqualTo(BUCKET);
    }

    @Test
    @DisplayName("Should default the name to files, which is the path a single attachment has always used")
    void shouldDefaultTheNameWhenNoneIsWritten() {

        // Arrange
        final FakeSourceType type = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN));

        // Act
        final StoreFileConfig result = SourceStoreFileConfigReader.read(type);

        // Assert
        assertThat(result.name()).isEqualTo(StoreFileConfig.DEFAULT_NAME);
        assertThat(result.isDefaultName()).isTrue();
    }

    @Test
    @DisplayName("Should read every attachment of a repeated declaration, in declaration order")
    void shouldReadEveryAttachmentOfTheRepeatedDeclaration() {

        // Arrange
        final FakeSourceType type = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
            .with(VALUE_ATTR,
                List.of(
                    FakeSourceAnnotation.of(STORE_FILE_FQN)
                        .with(NAME_ATTR, AUDIO)
                        .with(CONTENT_TYPES_ATTR, List.of("audio/*"))
                        .with(MAX_SIZE_ATTR, AUDIO_MAX_SIZE),
                    FakeSourceAnnotation.of(STORE_FILE_FQN)
                        .with(NAME_ATTR, ARTWORK)
                        .with(CONTENT_TYPES_ATTR, List.of(PNG_TYPE))
                        .with(MAX_SIZE_ATTR, "5MB"))));

        // Act
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);

        // Assert
        assertThat(result.enabled()).isTrue();
        assertThat(result.isMultiple()).as("both attachments must be seen, or the second is silently dropped").isTrue();
        assertThat(result.all()).extracting(StoreFileConfig::name).containsExactly(AUDIO, ARTWORK);
        assertThat(result.named(AUDIO).orElseThrow().maxSize())
            .as("each attachment keeps its own limit rather than sharing the looser one")
            .isEqualTo(AUDIO_MAX_SIZE);
        assertThat(result.named(ARTWORK).orElseThrow().contentTypes()).containsExactly(PNG_TYPE);
    }

    @Test
    @DisplayName("Should read a single declaration as one attachment, so nothing changes for an entity with one")
    void shouldReadTheSingleDeclarationAsOneAttachment() {

        // Arrange
        final FakeSourceType type
            = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(BUCKET_ATTR, BUCKET));

        // Act
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);

        // Assert
        assertThat(result.isMultiple()).isFalse();
        assertThat(result.firstUploadable().bucket()).isEqualTo(BUCKET);
        assertThat(result.firstUploadable().isDefaultName()).as("an unnamed attachment keeps the default path")
            .isTrue();
    }

    @Test
    @DisplayName("Should report no attachment when neither the annotation nor its container is present")
    void shouldReportNoAttachmentWhenNeitherFormIsPresent() {

        // Arrange
        final FakeSourceType type = document();

        // Act
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);

        // Assert
        assertThat(result.enabled()).isFalse();
        assertThat(result.all()).isEmpty();
    }

    @Test
    @DisplayName("Should name the duplicated attachment names, which cannot both be served")
    void shouldNameTheDuplicatedAttachmentNames() {

        // Arrange
        final FakeSourceType type = document().withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
            .with(VALUE_ATTR, List.of(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME_ATTR, AUDIO),
                FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME_ATTR, AUDIO))));

        // Act
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);

        // Assert
        assertThat(result.duplicatedNames()).as("the author needs to be told which name collides")
            .containsExactly(AUDIO);
    }
}
