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

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies how the server-side {@code @StoreFile} members are read, and what the resolved set answers
 * about derived and examined attachments.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentRoleReadingTest {

    /** The qualified name of the annotation under test. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when the annotation is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The container's single attribute, holding the repeated declarations. */
    private static final String VALUE_ATTR = "value";

    /** The {@code name} attribute name. */
    private static final String NAME_ATTR = "name";

    /** The {@code derive} attribute name. */
    private static final String DERIVE_ATTR = "derive";

    /** The uploaded source attachment's name. */
    private static final String ARTWORK = "artwork";

    /** The derived attachment's name. */
    private static final String RENDITION = "artworkRendition";

    /** The derivation bean the derived attachment names. */
    private static final String DERIVATION = "com.example.ArtworkRenditions";

    /** The inspector bean the source attachment names. */
    private static final String INSPECTOR = "com.example.PngSignature";

    @Test
    void shouldReadEveryServerSideMemberWhenWritten() {

        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(trackWithRenditions());

        assertThat(result.named(ARTWORK).orElseThrow().role()).as("the source holds one file and is inspected")
            .isEqualTo(new AttachmentRole(true, "", "", List.of(INSPECTOR)));
    }

    @Test
    void shouldReadTheDerivedAttachmentWithItsSourceAndDerivation() {

        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(trackWithRenditions());

        assertThat(result.named(RENDITION).orElseThrow().role()).isEqualTo(AttachmentRole.derived(ARTWORK, DERIVATION));
    }

    @Test
    void shouldTreatAnAttachmentWithoutServerSideMembersAsPlainlyUploaded() {

        final FakeSourceType type = track().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN));

        assertThat(SourceStoreFileConfigReader.read(type).role()).isEqualTo(AttachmentRole.uploaded());
    }

    @Test
    void shouldSkipDerivedAttachmentsWhenAskedForTheUploadableOne() {

        final FakeSourceType type = track().withAnnotation(
            FakeSourceAnnotation.of(STORE_FILES_FQN).with(VALUE_ATTR, List.of(derivedRendition(), uploadedArtwork())));

        assertThat(SourceStoreFileConfigReader.read(type).name())
            .as("a caller offering an upload must never be handed an attachment only the server writes")
            .isEqualTo(ARTWORK);
    }

    @Test
    void shouldListTheAttachmentsDerivedFromTheSource() {

        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(trackWithRenditions());

        assertThat(result.derivedFrom(ARTWORK)).extracting(StoreFileConfig::name).containsExactly(RENDITION);
    }

    @Test
    void shouldExamineTheSourceOfDerivedAttachmentsEvenWithoutAnInspector() {

        final FakeSourceType type = track().withAnnotation(
            FakeSourceAnnotation.of(STORE_FILES_FQN).with(VALUE_ATTR, List.of(uploadedArtwork(), derivedRendition())));
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);

        assertThat(List.of(result.isExamined(result.named(ARTWORK).orElseThrow()),
            result.isExamined(result.named(RENDITION).orElseThrow())))
            .as("the source is read whole to derive from it; the derived attachment receives no upload")
            .containsExactly(true, false);
    }

    @Test
    void shouldReadTheBackgroundTimingOfDerivedAttachment() {

        // Arrange
        final FakeSourceType type = track().withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
            .with(VALUE_ATTR, List.of(uploadedArtwork(), backgroundRendition())));

        // Act
        final AttachmentRole role = SourceStoreFileConfigReader.readAll(type).named(RENDITION).orElseThrow().role();

        // Assert
        assertThat(role).isEqualTo(AttachmentRole.derived(ARTWORK, DERIVATION).derivedWhen(Derive.IN_BACKGROUND));
        assertThat(role.isDerivedInBackground()).isTrue();
    }

    @Test
    void shouldReadTheChecksumDedupeOfAnUploadedAttachment() {

        final FakeSourceType type
            = track().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with("dedupe", Dedupe.CHECKSUM.name()));

        final AttachmentRole role = SourceStoreFileConfigReader.read(type).role();

        assertThat(role.deduplicates()).isTrue();
        assertThat(role).isEqualTo(AttachmentRole.uploaded().deduplicatedBy(Dedupe.CHECKSUM));
    }

    @Test
    void shouldNotDeduplicateWhenNoPolicyIsWritten() {

        final FakeSourceType type = track().withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN));

        assertThat(SourceStoreFileConfigReader.read(type).role().deduplicates()).isFalse();
    }

    @Test
    void shouldDeriveOnUploadWhenNoTimingIsWritten() {

        // Act
        final AttachmentRole role
            = SourceStoreFileConfigReader.readAll(trackWithRenditions()).named(RENDITION).orElseThrow().role();

        // Assert
        assertThat(role.derive()).isEqualTo(Derive.ON_UPLOAD);
    }

    // A background derivation reads the stored file after the upload is answered: the upload itself streams as
    // sent, yet the file is still read whole, so it must still declare a maximum size.
    @Test
    void shouldReadTheSourceWholeButNotBeforeStoringWhenOnlyDerivedInTheBackground() {

        // Arrange
        final FakeSourceType type = track().withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
            .with(VALUE_ATTR, List.of(uploadedArtwork(), backgroundRendition())));
        final StoreFileConfigs result = SourceStoreFileConfigReader.readAll(type);
        final StoreFileConfig artwork = result.named(ARTWORK).orElseThrow();

        // Act
        final List<Boolean> answers = List.of(result.isExamined(artwork), result.isReadWhole(artwork));

        // Assert
        assertThat(answers).containsExactly(false, true);
    }

    @Test
    void shouldNameTheJobKindOfBackgroundDerivationOnce() {

        assertThat(AttachmentNames.derivationJobKind("Recording", "artworkBackdrop"))
            .isEqualTo("recording.artworkBackdrop.derive");
    }

    private static FakeSourceType trackWithRenditions() {

        return track().withAnnotation(FakeSourceAnnotation.of(STORE_FILES_FQN)
            .with(VALUE_ATTR,
                List.of(FakeSourceAnnotation.of(STORE_FILE_FQN)
                    .with(NAME_ATTR, ARTWORK)
                    .with("single", true)
                    .with("inspectors", List.of(INSPECTOR)), derivedRendition())));
    }

    private static FakeSourceAnnotation uploadedArtwork() {

        return FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME_ATTR, ARTWORK);
    }

    private static FakeSourceAnnotation backgroundRendition() {

        return derivedRendition().with(DERIVE_ATTR, Derive.IN_BACKGROUND.name());
    }

    private static FakeSourceAnnotation derivedRendition() {

        return FakeSourceAnnotation.of(STORE_FILE_FQN)
            .with(NAME_ATTR, RENDITION)
            .with("derivedFrom", ARTWORK)
            .with("derivation", DERIVATION);
    }

    private static FakeSourceType track() {

        return FakeSourceType.of("com.example.Track", SourceShape.RECORD, List.of("id"), List.of());
    }
}
