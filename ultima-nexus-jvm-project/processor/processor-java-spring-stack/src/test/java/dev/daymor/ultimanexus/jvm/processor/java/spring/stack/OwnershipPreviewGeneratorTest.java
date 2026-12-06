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
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig.ReadGrantConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the preview surface generated for an owned entity whose read grant declares a preview: a record holding the
 * identifier and the previewed fields only, and a controller reading it through the ownership previews.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipPreviewGeneratorTest {

    /** The package of the entity. */
    private static final String PACKAGE = "com.example";

    /** The text {@code Playlist}, which several cases share. */
    private static final String ENTITY = "Playlist";

    /** The previewed property. */
    private static final String NAME = "name";

    /** The hidden owner property. */
    private static final String OWNER = "owner";

    /** The processor name stamped on the output. */
    private static final String PROCESSOR = "com.example.TestProcessor";

    @Test
    void shouldServeOnePreviewOnlyWhenTheGrantDeclaresIt() {

        assertThat(OwnershipPreviewGenerator.served(ownedEntity(true, InputAdapterKind.REST))).isTrue();
        assertThat(OwnershipPreviewGenerator.served(ownedEntity(false, InputAdapterKind.REST))).isFalse();
        assertThat(OwnershipPreviewGenerator.served(ownedEntity(true, InputAdapterKind.CLI))).isFalse();
    }

    @Test
    void shouldRenderOneRecordOfTheIdentifierAndThePreviewedFieldsOnly() {

        final String source = OwnershipPreviewGenerator.renderRecord(ownedEntity(true, InputAdapterKind.REST),
            List.of(NAME), PROCESSOR);

        assertThat(source).contains("package com.example;")
            .contains("public record PlaylistPreview(")
            .contains("java.util.UUID id")
            .contains("java.lang.String name")
            .doesNotContain(OWNER)
            .contains("@javax.annotation.processing.Generated(\"" + PROCESSOR + "\")");
    }

    @Test
    void shouldGenerateOneBlockingControllerReadingThePreviewsOnly() {

        final EntityMetadata metadata = ownedEntity(true, InputAdapterKind.REST);
        final String source
            = OwnershipPreviewGenerator.controller(metadata, List.of(NAME), false, PROCESSOR).toString();

        assertThat(source).contains("@RequestMapping(\"/playlists\")")
            .contains("@GetMapping(\"/previews\")")
            .contains("@GetMapping(\"/{id}/preview\")")
            .contains("OwnershipPreviews previews")
            .contains("previews.list(resolvedPolicy())")
            .contains("ResponseEntity.notFound()")
            .contains("row.value(0, String.class)")
            .doesNotContain("Flux")
            .doesNotContain("Service");
    }

    @Test
    void shouldGenerateOneReactiveControllerOnWebFluxEntities() {

        final EntityMetadata metadata = ownedEntity(true, InputAdapterKind.REST);
        final String source = OwnershipPreviewGenerator.controller(metadata, List.of(NAME), true, PROCESSOR).toString();

        assertThat(source).contains("ReactiveOwnershipPreviews previews")
            .contains("Flux<PlaylistPreview> previews()")
            .contains("Mono<ResponseEntity<PlaylistPreview>> preview(")
            .contains("ReactorFlow.toFlux(previews.list(resolvedPolicy()))");
    }

    private static EntityMetadata ownedEntity(final boolean preview, final InputAdapterKind input) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoTypology typology
            = DtoTypology.single(ClassName.get(PACKAGE, "PlaylistDto"), ClassName.get(PACKAGE, ENTITY),
                ClassName.get(PACKAGE, "PlaylistDtoMapper"), ClassName.get(PACKAGE, "PlaylistEntityMapper"));
        final List<String> previewValues;
        final List<String> previewFields;

        if (preview) {

            previewValues = List.of("INVITED");
            previewFields = List.of(NAME);
        } else {

            previewValues = List.of();
            previewFields = List.of();
        }
        final OwnershipConfig ownership = new OwnershipConfig(true, OWNER, List.of(), false, "", "", "",
            List.of(new ReadGrantConfig("com.example.Share", ENTITY, "invitee", "status", List.of("ACCEPTED"),
                previewValues, previewFields)));

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, "PlaylistEntity"), typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/playlists")
            .persistence(ENTITY, SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(string(NAME), string(OWNER)), List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }

    private static PropertyDescriptor string(final String name) {

        return new PropertyDescriptor(name, ClassName.get(String.class), List.of(), false, false, false, null);
    }
}
