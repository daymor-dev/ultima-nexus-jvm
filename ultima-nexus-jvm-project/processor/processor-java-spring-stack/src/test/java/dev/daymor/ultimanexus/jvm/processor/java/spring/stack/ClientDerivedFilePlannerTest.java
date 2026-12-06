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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the typed-client operations of server-computed attachments: an attachment holding one
 * file gains reads needing no file id, and a derived attachment offers reads only.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ClientDerivedFilePlannerTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the entity. */
    private static final String TRACK = "Track";

    /** The uploaded source attachment. */
    private static final String ARTWORK = "artwork";

    /** The sizes the preview is rendered at. */
    private static final List<Integer> SIZES = List.of(144, 512);

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldOfferReadsOnlyForDerivedAttachments() {

        assertThat(plan()).extracting(ClientOperationDescriptor::methodName)
            .as("no client may upload to, or delete from, what only the server writes")
            .doesNotContain("uploadArtworkRenditionFile", "deleteArtworkRenditionFile")
            .contains("listArtworkRenditionFiles", "downloadArtworkRenditionFile");
    }

    @Test
    void shouldAddressDerivedFilesByVariantName() {

        assertThat(plan()).filteredOn(operation -> "artworkRenditionVariantUrl".equals(operation.methodName()))
            .singleElement()
            .extracting(ClientOperationDescriptor::pathTemplate)
            .isEqualTo("/{id}/artworkRendition/variants/{variant}");
    }

    @Test
    void shouldKeepFreeFormVariantWhenDerivationNamesItAtRuntime() {

        assertThat(variantTypeOf(plan(), "downloadArtworkRenditionVariant")).isEqualTo(ClassName.get(String.class));
    }

    // Image renditions are named by their declaration, so the client offers the closed set it nests.
    @Test
    void shouldTypeVariantByNestedEnumWhenDeclarationFixesTheNames() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        ClientFilePlanner.plan(operations, metadata(),
            new StoreFileConfigs(List.of(
                new StoreFileConfig(true, ARTWORK, "", "5MB", List.of(), FileDisposition.AUTO,
                    new AttachmentRole(true, "", "", List.of())),
                new StoreFileConfig(true, "artworkPreview", "", "", List.of(), FileDisposition.AUTO,
                    AttachmentRole.imageRenditions(ARTWORK,
                        ImageRenditionConfig.of("1:1", SIZES, ImageFormat.WEBP, ImageRenditions.DEFAULT_QUALITY))))));

        assertThat(variantTypeOf(operations, "downloadArtworkPreviewVariant"))
            .isEqualTo(ClassName.get("", "ArtworkPreviewVariant"));
    }

    @Test
    void shouldReadTheCurrentFileWithoutItsIdWhenTheAttachmentHoldsOne() {

        assertThat(plan()).extracting(ClientOperationDescriptor::methodName)
            .contains("downloadCurrentArtworkFile", "currentArtworkFileUrl", "uploadArtworkFile");
    }

    // The upload of the source is answered before a background derivation has run, so the client is offered the
    // read a caller polls to learn when the derived files exist; an attachment derived on upload needs none.
    @Test
    void shouldOfferTheDerivationStateWhenTheAttachmentIsDerivedInTheBackground() {

        // Arrange
        final List<ClientOperationDescriptor> operations = new ArrayList<>();

        // Act
        ClientFilePlanner.plan(operations, metadata(),
            new StoreFileConfigs(List.of(
                new StoreFileConfig(true, ARTWORK, "", "5MB", List.of(), FileDisposition.AUTO,
                    new AttachmentRole(true, "", "", List.of())),
                new StoreFileConfig(true, "artworkBackdrop", "", "", List.of(), FileDisposition.AUTO,
                    AttachmentRole.derived(ARTWORK, "com.example.Backdrops").derivedWhen(Derive.IN_BACKGROUND)))));

        // Assert
        assertThat(operations).filteredOn(operation -> "artworkBackdropDerivation".equals(operation.methodName()))
            .singleElement()
            .satisfies(operation -> assertThat(
                List.of(operation.method(), operation.pathTemplate(), String.valueOf(operation.responseType())))
                .containsExactly("GET", "/{id}/artworkBackdrop/derivation",
                    "dev.daymor.ultimanexus.jvm.application.contract.job.JobStatus"));
    }

    @Test
    void shouldOfferNoDerivationStateWhenTheAttachmentIsDerivedOnUpload() {

        assertThat(plan()).extracting(ClientOperationDescriptor::methodName)
            .doesNotContain("artworkRenditionDerivation");
    }

    private static TypeName variantTypeOf(final List<ClientOperationDescriptor> operations, final String method) {

        return operations.stream()
            .filter(operation -> method.equals(operation.methodName()))
            .findFirst()
            .orElseThrow()
            .pathParameters()
            .getLast()
            .type();
    }

    private static List<ClientOperationDescriptor> plan() {

        final List<ClientOperationDescriptor> operations = new ArrayList<>();
        ClientFilePlanner.plan(operations, metadata(),
            new StoreFileConfigs(List.of(
                new StoreFileConfig(true, ARTWORK, "", "5MB", List.of(), FileDisposition.AUTO,
                    new AttachmentRole(true, "", "", List.of())),
                new StoreFileConfig(true, "artworkRendition", "", "", List.of(), FileDisposition.AUTO,
                    AttachmentRole.derived(ARTWORK, "com.example.ArtworkRenditions")))));

        return operations;
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, TRACK, ClassName.get(PACKAGE_NAME, TRACK), ClassName.get(PACKAGE_NAME, "TrackEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/tracks")
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
