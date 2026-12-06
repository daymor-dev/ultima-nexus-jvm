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
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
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
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests verifying that {@link FileStorageCoordinator} emits the reactive
 * file stack — an R2DBC {@code @Table} metadata entity and a non-blocking
 * WebFlux file controller — when the entity carries the reactive REST input
 * adapter, and the blocking servlet stack otherwise.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFileStorageCoordinatorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Manifest";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "ManifestEntity";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/manifests";

    /** How the generated bean declares the file table. */
    private static final String FILE_TABLE_DECLARATION
        = "new FileKeyTable(\"manifest_file\", \"id\", \"owner_id\", \"storage_key\")";

    /** The generated file controller simple name. */
    private static final String FILE_CONTROLLER = "ManifestFileSubResourceController";

    /** The generated file metadata entity simple name. */
    private static final String FILE_ENTITY = "ManifestFileEntity";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The {@code "class"} assertion description. */
    private static final String CLASS = "class";

    /** The {@code "class "} declaration prefix. */
    private static final String CLASS_DECL = "class ";

    @Test
    void shouldEmitReactiveFileControllerWhenReactiveRestInput() {

        final String controller = controllerSource(generate(reactivePlan()));

        assertThat(controller).as(CLASS).contains(CLASS_DECL + FILE_CONTROLLER);
        assertThat(controller).as("reactive port").contains("ReactiveFileStoragePort fileStoragePort");
        assertThat(controller).as("r2dbc template").contains("R2dbcEntityTemplate template");
        assertThat(controller).as("multipart part").contains("FilePart file");
        assertThat(controller).as("mono upload").contains("Mono<ResponseEntity<?>> upload");
        assertThat(controller).as("flux download body").contains("Mono<ResponseEntity<Flux<DataBuffer>>> download");
        assertThat(controller).as("no blocking multipart").doesNotContain("MultipartFile");
    }

    @Test
    void shouldEmitR2dbcMetadataEntityWhenReactiveRestInput() {

        final String entity = entitySource(generate(reactivePlan()));

        assertThat(entity).as(CLASS).contains(CLASS_DECL + FILE_ENTITY);
        assertThat(entity).as("r2dbc table").contains("@Table(\"manifest_file\")");
        assertThat(entity).as("no jpa entity").doesNotContain("jakarta.persistence");
    }

    @Test
    void shouldEmitBlockingFileControllerWhenServletRestInput() {

        final List<JavaFile> files = generate(servletPlan());
        final String controller = controllerSource(files);

        assertThat(controller).as("blocking multipart").contains("MultipartFile file");
        assertThat(controller).as("blocking port").contains("FileStoragePort fileStoragePort");
        assertThat(controller).as("no webflux part").doesNotContain("FilePart");
    }

    @Test
    void shouldPublishWhereTheKeysAreRecordedOnTheReactiveStack() {

        assertThat(tablesSource(generate(reactivePlan()))).contains("return \"manifest\";")
            .contains(FILE_TABLE_DECLARATION);
    }

    @Test
    void shouldPublishWhereTheKeysAreRecordedOnTheBlockingStack() {

        assertThat(tablesSource(generate(servletPlan()))).contains("implements AttachmentFileTables")
            .contains(FILE_TABLE_DECLARATION);
    }

    private static String tablesSource(final List<JavaFile> files) {

        return files.stream()
            .filter(file -> "ManifestFileTables".equals(file.typeSpec.name))
            .findFirst()
            .orElseThrow()
            .toString();
    }

    private static List<JavaFile> generate(final AdapterPlan plan) {

        return new FileStorageCoordinator(metadata(plan), PROCESSOR_NAME,
            StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO), new DefaultIdentityMethodBuilder(),
            "com.example.jooq").generate();
    }

    private static String controllerSource(final List<JavaFile> files) {

        return files.stream()
            .filter(file -> FILE_CONTROLLER.equals(file.typeSpec.name))
            .findFirst()
            .orElseThrow()
            .toString();
    }

    private static String entitySource(final List<JavaFile> files) {

        return files.stream()
            .filter(file -> FILE_ENTITY.equals(file.typeSpec.name))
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

        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("manifest", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
