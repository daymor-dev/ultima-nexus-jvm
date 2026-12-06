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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests verifying that {@link FileStorageCoordinator} generates the derivation of an
 * {@code @ImageRenditions} attachment and wires it into the source's pipeline on both stacks, exactly as
 * a hand-written derivation is.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ImageRenditionsCoordinatorTest {

    /** The inline derivation call of an upload-time rendition. */
    private static final String DERIVE_CALL = "thumbnailDerivation.derive(upload)";

    /** The media type the photo accepts. */
    private static final String PNG = "image/png";

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Member";

    /** The processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The uploaded source attachment. */
    private static final String PHOTO = "photo";

    /** The derivation generated for the thumbnails. */
    private static final String RENDITIONS = "MemberThumbnailImageRenditions";

    /** The source's generated attachment service. */
    private static final String ATTACHMENTS = "MemberPhotoFileAttachments";

    /** How the source's service is handed the generated derivation. */
    private static final String INJECTED = "MemberThumbnailImageRenditions thumbnailDerivation";

    /** The job handler generated for thumbnails derived in the background. */
    private static final String DERIVATION_JOB = "MemberThumbnailDerivation";

    /** The package of the jOOQ {@code Tables} class, unused by these stacks. */
    private static final String JOOQ_TABLES = "com.example.jooq";

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The quality the thumbnails are encoded at. */
    private static final int QUALITY = 82;

    @Test
    void shouldGenerateTheDerivationWithTheThumbnailsWhenServlet() {

        // Act
        final List<JavaFile> files = thumbnailCoordinator(servletPlan()).generate();

        // Assert
        assertThat(sourceOf(files, RENDITIONS)).contains("VARIANT_144 = \"144.webp\"")
            .contains("implements FileDerivation");
    }

    @Test
    void shouldGenerateTheDerivationWithTheThumbnailsWhenReactive() {

        // Act
        final List<JavaFile> files = thumbnailCoordinator(reactivePlan()).generate();

        // Assert
        assertThat(sourceOf(files, RENDITIONS)).contains("VARIANT_512 = \"512.webp\"");
    }

    @Test
    void shouldHandTheGeneratedDerivationToTheSourceServiceWhenServlet() {

        // Act
        final List<JavaFile> files = photoCoordinator(servletPlan()).generate();

        // Assert
        assertThat(sourceOf(files, ATTACHMENTS)).contains(INJECTED).contains(DERIVE_CALL);
    }

    @Test
    void shouldHandTheGeneratedDerivationToTheSourceServiceWhenReactive() {

        // Act
        final List<JavaFile> files = photoCoordinator(reactivePlan()).generate();

        // Assert
        assertThat(sourceOf(files, ATTACHMENTS)).contains(INJECTED);
    }

    @Test
    void shouldGenerateNoDerivationForTheUploadedSource() {

        // Act
        final List<JavaFile> files = photoCoordinator(servletPlan()).generate();

        // Assert
        assertThat(files).extracting(file -> file.typeSpec.name).doesNotContain(RENDITIONS);
    }

    @Test
    void shouldNameTheDerivationAfterTheAttachmentStem() {

        // Act
        final ClassName type = FileStorageCoordinator.imageRenditionsType(metadata(servletPlan()), thumbnail());

        // Assert
        assertThat(type).isEqualTo(ClassName.get(PACKAGE_NAME, RENDITIONS));
    }

    @Test
    void shouldGenerateTheJobHandlerAndLeaveTheDerivationOutOfTheUploadWhenDerivedInTheBackgroundOnServlet() {

        // Act
        final List<JavaFile> files = backgroundPhotoCoordinator(servletPlan()).generate();

        // Assert
        assertThat(sourceOf(files, DERIVATION_JOB)).contains("implements JobHandler").contains(INJECTED);
        assertThat(sourceOf(files, ATTACHMENTS)).doesNotContain(DERIVE_CALL)
            .contains("jobQueue.enqueue(JobRequest.of(MemberThumbnailDerivation.KIND");
    }

    @Test
    void shouldGenerateTheReactiveJobHandlerWhenDerivedInTheBackgroundOnReactive() {

        // Act
        final List<JavaFile> files = backgroundPhotoCoordinator(reactivePlan()).generate();

        // Assert
        assertThat(sourceOf(files, DERIVATION_JOB)).contains("implements ReactiveJobHandler");
    }

    @Test
    void shouldReadTheCurrentUploadFromTheSourceRepositoryWhenDerivedInTheBackground() {

        // Act
        final List<JavaFile> files = backgroundPhotoCoordinator(servletPlan()).generate();

        // Assert
        assertThat(sourceOf(files, "MemberPhotoFileRepository"))
            .contains("SELECT source_id FROM member_photo_current WHERE owner_id = :ownerId\"")
            .contains("Optional<UUID> findCurrentSourceId(");
    }

    private static FileStorageCoordinator backgroundPhotoCoordinator(final AdapterPlan plan) {

        final StoreFileConfig photo = new StoreFileConfig(true, PHOTO, "", "5MB", List.of(PNG), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
        final StoreFileConfig thumbnail = thumbnail();
        final StoreFileConfig background = new StoreFileConfig(true, thumbnail.name(), "", "", List.of(),
            FileDisposition.AUTO, thumbnail.role().derivedWhen(Derive.IN_BACKGROUND));

        return new FileStorageCoordinator(metadata(plan), PROCESSOR_NAME, photo, new DefaultIdentityMethodBuilder(),
            JOOQ_TABLES, List.of(background));
    }

    private static FileStorageCoordinator thumbnailCoordinator(final AdapterPlan plan) {

        return new FileStorageCoordinator(metadata(plan), PROCESSOR_NAME, thumbnail(),
            new DefaultIdentityMethodBuilder(), JOOQ_TABLES);
    }

    private static FileStorageCoordinator photoCoordinator(final AdapterPlan plan) {

        final StoreFileConfig photo = new StoreFileConfig(true, PHOTO, "", "5MB", List.of(PNG), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));

        return new FileStorageCoordinator(metadata(plan), PROCESSOR_NAME, photo, new DefaultIdentityMethodBuilder(),
            JOOQ_TABLES, List.of(thumbnail()));
    }

    private static StoreFileConfig thumbnail() {

        return new StoreFileConfig(true, "thumbnail", "", "", List.of(), FileDisposition.AUTO, AttachmentRole
            .imageRenditions(PHOTO, ImageRenditionConfig.of("1:1", List.of(SMALL, LARGE), ImageFormat.WEBP, QUALITY)));
    }

    private static String sourceOf(final List<JavaFile> files, final String simpleName) {

        return files.stream()
            .filter(file -> simpleName.equals(file.typeSpec.name))
            .findFirst()
            .orElseThrow()
            .toString();
    }

    private static AdapterPlan reactivePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static AdapterPlan servletPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    private static EntityMetadata metadata(final AdapterPlan plan) {

        final TypeName idType = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "MemberEntity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), "/members")
            .persistence("member", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
