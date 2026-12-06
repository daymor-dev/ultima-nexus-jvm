/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.UiFieldDeclaration;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.AttachmentRole;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated frontend full-stack suite's description of the create form: an entity with
 * image renditions has its suite assert every created row leads with its picture, and an entity without
 * keeps the suite it had.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendFunctionalTestEmitterTest {

    /** The entity package. */
    private static final String PACKAGE = "com.example.shipping";

    /** The entity simple name. */
    private static final String ENTITY = "Parcel";

    /** The processor name stamped on the output. */
    private static final String PROCESSOR = "proc.Name";

    /** The suffix of a generated entity type. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The related entity. */
    private static final String TEAM = "Team";

    /** The only form value a submission carries when nothing else is sampled. */
    private static final String LABEL_ONLY = "Map.of(\"label\", \"Sample label\")";

    /** The field shown with the relationship. */
    private static final String SECTION_FIELD = "section";

    /** The relationship's field name. */
    private static final String TEAM_FIELD = "team";

    /** The uploaded source attachment. */
    private static final String PHOTO_NAME = "photo";

    /** The small size. */
    private static final int SMALL = 144;

    /** The large size. */
    private static final int LARGE = 512;

    /** The default encoding quality. */
    private static final int QUALITY = 82;

    /** The suite asserting each row leads with its picture. */
    private static final String THUMBNAIL_SUITE = "FTFrontendThumbnailTest";

    /** The suite adding a file through the edit page. */
    private static final String UPLOAD_SUITE = "FTFrontendUploadTest";

    /** The package the jOOQ code generator writes its {@code Tables} class to. */
    private static final String TABLES_PACKAGE = PACKAGE + ".jooq";

    /** An unsecured application. */
    private static final SecurityRolesResolver.SecurityRoles UNSECURED
        = new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), false, TenantResolverOption.HEADER);

    @Test
    void shouldBootTheServletStackTheViewsAreServedOn() {

        // Act
        final String suite = emitted(new StoreFileConfigs(List.of()));

        // Assert
        assertThat(suite).contains("properties = \"spring.main.web-application-type=servlet\"")
            .contains("WebEnvironment.RANDOM_PORT");
    }

    @Test
    void shouldAssertRowsLeadWithTheirPictureWhenTheEntityHasImageRenditions() {

        final String suite = emitted(new StoreFileConfigs(List.of(photo(), thumbnail())));

        assertThat(suite).contains("\"/photoThumbnail/variants/144.webp\", ");
    }

    @Test
    void shouldAddGeneratedImageToThePictureSourceWhenNoAttachmentStoresWhatItIsSent() {

        final String suite = emitted(new StoreFileConfigs(List.of(photo(), thumbnail())));

        assertThat(suite).contains("new FrontendUpload(\"photo\", \"image/png\", \"attachment.png\", true))");
    }

    @Test
    void shouldAddSampleOfDeclaredTypeToAttachmentStoringWhatItIsSent() {

        final StoreFileConfig manual
            = new StoreFileConfig(true, "manual", "", "", List.of("application/pdf"), FileDisposition.AUTO);

        final String suite = emitted(new StoreFileConfigs(List.of(manual)));

        assertThat(suite).contains("new FrontendUpload(\"manual\", \"application/pdf\", \"attachment.pdf\", false))");
    }

    @Test
    void shouldDescribeNoPictureWhenTheEntityHasNone() {

        final String suite = emitted(StoreFileConfigs.none());

        assertThat(suite).contains("new FrontendCreateForm(").contains(", null, null)").doesNotContain("variants");
    }

    @Test
    void shouldMixInThePictureSuiteOnlyWhenTheEntityHasImageRenditions() {

        assertThat(emitted(new StoreFileConfigs(List.of(photo(), thumbnail())))).contains(THUMBNAIL_SUITE);
        assertThat(emitted(StoreFileConfigs.none())).doesNotContain(THUMBNAIL_SUITE);
    }

    @Test
    void shouldMixInTheUploadSuiteOnlyWhenTheEditPageOffersAnUpload() {

        assertThat(emitted(new StoreFileConfigs(List.of(photo(), thumbnail())))).contains(UPLOAD_SUITE);
        assertThat(emitted(StoreFileConfigs.none())).doesNotContain(UPLOAD_SUITE);
    }

    // A frontend that selected only the Vaadin backend has no htmx route to drive, and a test that can only skip
    // is no test: the data-binding is proven by the generated browserless render test instead.
    @Test
    void shouldEmitNoSuiteForFrontendWithoutTheHtmxBackend() {

        final EntityMetadata metadata = metadata(false, false, false, false, "vaadin");

        assertThat(FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), PROCESSOR,
            GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE))
            .isNull();
    }

    // The form chooses an optional relationship from rows the test never stored, so the test submits none.
    @Test
    void shouldSubmitNoChoiceForAnOptionalRelationship() {

        final EntityMetadata metadata = metadata(true, true);
        final JavaFile file
            = FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), PROCESSOR,
                GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE);

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains(LABEL_ONLY).doesNotContain(TEAM_FIELD);
    }

    // The server stores nothing for a field shown with a relationship while none is chosen, and the test chooses none,
    // so expecting its sample value back on the page would fail a correct application.
    @Test
    void shouldSubmitNoValueForFieldShownWithRelationship() {

        final EntityMetadata metadata = metadata(true, true, true, true);
        final JavaFile file
            = FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), PROCESSOR,
                GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE);

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains(LABEL_ONLY).doesNotContain(SECTION_FIELD);
    }

    @Test
    void shouldStillSubmitFieldWithoutRelationshipItIsShownWith() {

        final EntityMetadata metadata = metadata(true, true, true, false);
        final JavaFile file
            = FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), PROCESSOR,
                GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE);

        assertThat(file).isNotNull();
        assertThat(file.toString()).contains("\"label\", \"Sample label\"").contains("\"section\", \"Sample section\"");
    }

    // A row that cannot be stored without its parent cannot be created by a form this test submits with no choice.
    @Test
    void shouldEmitNoSuiteForRelationshipTheRowCannotBeStoredWithout() {

        final EntityMetadata metadata = metadata(true, false);

        assertThat(FrontendFunctionalTestEmitter.emit(metadata, FrontendViewModel.of(metadata, Set.of()), PROCESSOR,
            GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, StoreFileConfigs.none(), TABLES_PACKAGE))
            .isNull();
    }

    private static String emitted(final StoreFileConfigs storeFiles) {

        final EntityMetadata metadata = metadata();
        final FrontendViewModel view = FrontendViewModel.of(metadata, Set.of());
        final JavaFile file = FrontendFunctionalTestEmitter.emit(metadata, view, PROCESSOR,
            GenerateTestsConfig.TestProfileConfig.defaults(), UNSECURED, storeFiles, TABLES_PACKAGE);

        assertThat(file).as("a server-rendered frontend gets a full-stack suite").isNotNull();
        return file.toString();
    }

    private static StoreFileConfig photo() {

        return new StoreFileConfig(true, PHOTO_NAME, "", "5MB", List.of("image/png"), FileDisposition.AUTO,
            new AttachmentRole(true, "", "", List.of()));
    }

    private static StoreFileConfig thumbnail() {

        return new StoreFileConfig(true, "photoThumbnail", "", "", List.of(), FileDisposition.AUTO,
            AttachmentRole.imageRenditions(PHOTO_NAME,
                ImageRenditionConfig.of("1:1", List.of(SMALL, LARGE), ImageFormat.WEBP, QUALITY)));
    }

    private static EntityMetadata metadata() {

        return metadata(false, false);
    }

    private static EntityMetadata metadata(final boolean withTeam, final boolean teamOptional) {

        return metadata(withTeam, teamOptional, false, false);
    }

    private static EntityMetadata metadata(
        final boolean withTeam, final boolean teamOptional, final boolean withSection,
        final boolean sectionShownWithTeam) {

        return metadata(withTeam, teamOptional, withSection, sectionShownWithTeam, "htmx");
    }

    private static EntityMetadata metadata(
        final boolean withTeam, final boolean teamOptional, final boolean withSection,
        final boolean sectionShownWithTeam, final String backend) {

        FrontendDirective directive = FrontendDirective.of("", "SERVICE", List.of(backend), false, false);

        if (sectionShownWithTeam) {

            directive = directive.withFields(Map.of(SECTION_FIELD, new UiFieldDeclaration("", TEAM_FIELD, "")));
        }
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final TypeName idType = TypeName.get(UUID.class);
        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null));

        if (withSection) {

            properties.add(new PropertyDescriptor(SECTION_FIELD, ClassName.get(String.class), List.of(), false, false,
                false, null));
        }

        if (withTeam) {

            final List<AnnotationSpec> optional = new ArrayList<>();

            if (teamOptional) {

                optional.add(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
            }
            properties.add(new PropertyDescriptor(TEAM_FIELD, ClassName.get(PACKAGE, TEAM), optional, false, false,
                false, RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                    ClassName.get(PACKAGE, TEAM + ENTITY_SUFFIX), ClassName.get(PACKAGE, TEAM), "parcels")));
        }

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + ENTITY_SUFFIX))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/parcels")
            .persistence("parcel", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
