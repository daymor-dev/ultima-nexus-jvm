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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTBulkUpdateTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity exposing a body-driven
 * bulk-update surface ({@code @Bulk(operations = UPDATE_ALL)}) whose
 * request topology is SAME-mode (the request DTO carries the entity
 * {@code id}, so each item can target its row by id).
 *
 * <p>
 * The valid body persists two rows through the repository and returns
 * the {@code {"items":[{id,…fields…},…]}} envelope binding each
 * persisted id to a full-update body. The mixed body is identical plus
 * one item whose chosen {@code String} field carries an over-width
 * value; its partial-failure test runs only where
 * {@link BulkDeferredFailureAccessMethods} proves that value fails at the
 * database — a generated over-width value can otherwise trip a
 * domain-record invariant that throws before the bulk executor runs.
 * </p>
 *
 * <p>
 * A SPLIT or custom request DTO (whose body has no {@code id}) cannot
 * bind items to rows this way and relies on a hand-written bulk-update
 * FT, as does an entity with no writable {@code String} field to
 * over-fill for the mixed body.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkUpdateAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Number of items the synthesised valid and mixed bodies carry. */
    private static final int ITEM_COUNT = 2;

    /** How many rows {@link #persistTwoRows} seeds: row indexes from this one on are free for other values. */
    static final int SEEDED_ROWS = ITEM_COUNT;

    /** Character count of the over-width value — past the default {@code varchar(255)}. */
    private static final int OVERSIZED_LENGTH = 300;

    /** Opening of the {@code {"items":[}} bulk envelope. */
    private static final String ITEMS_OPEN = "{\"items\":[";

    /** Closing of the {@code ]}} bulk envelope. */
    private static final String ITEMS_CLOSE = "]}";

    /** Codegen format concatenating the two-item envelope around the runtime ids. */
    private static final String TWO_ITEM_RETURN = "return $S + firstId + $S + secondId + $S";

    private BulkUpdateAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the bulk-update suite should be mixed in.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.bulk().hasBulkUpdate()
            && metadata.naming().dtoTypology().isSame()
            && EmitterFields.firstMutableStringField(metadata) != null;
    }

    /**
     * Adds the bulk-update template-method overrides to the builder when
     * the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param target      where the updated rows are seeded
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SeedTarget target) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(validBodyMethod(metadata, flags.writes().hasSave(), target));

        // FTBulkSaveTest and FTBulkUpdateTest both declare getExpectedValidItemCount() with the same two-item
        // contract, so when both suites are mixed in BulkSaveAccessMethods already supplies the single
        // implementation that satisfies both — emitting it again would be a duplicate-method compile error.
        if (!BulkSaveAccessMethods.applies(metadata, flags)) {

            typeBuilder.addMethod(intMethod("getExpectedValidItemCount", ITEM_COUNT));
        }
    }

    /**
     * Adds the mixed-body template method of {@code FTBulkUpdatePartialFailureTest} when the bulk-update suite
     * applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param target      where the updated rows are seeded
     */
    static void addMixedBody(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final SeedTarget target) {

        if (!applies(metadata, flags)) {

            return;
        }
        typeBuilder.addMethod(mixedBodyMethod(metadata, EmitterFields.firstMutableStringField(metadata),
            flags.writes().hasSave(), target));
    }

    private static
        MethodSpec validBodyMethod(final EntityMetadata metadata, final boolean hasSave, final SeedTarget target) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("createValidBulkUpdateBody").addModifiers(Modifier.PUBLIC).returns(String.class);
        persistTwoRows(method, metadata, hasSave, target);

        final String firstSuffix = FtRequestBodyEmitter.idBodySuffix(metadata, SeedRows.values(metadata, 0, Map.of()));
        final String secondSuffix = FtRequestBodyEmitter.idBodySuffix(metadata, SeedRows.values(metadata, 1, Map.of()));
        return method
            .addStatement(TWO_ITEM_RETURN, openWithPrefix(), firstSuffix + "," + FtRequestBodyEmitter.idBodyPrefix(),
                secondSuffix + ITEMS_CLOSE)
            .build();
    }

    private static MethodSpec mixedBodyMethod(
        final EntityMetadata metadata, final String oversizedField, final boolean hasSave, final SeedTarget target) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("createMixedBulkUpdateBody").addModifiers(Modifier.PUBLIC).returns(String.class);
        persistTwoRows(method, metadata, hasSave, target);

        final String validSuffix = FtRequestBodyEmitter.idBodySuffix(metadata, SeedRows.values(metadata, 0, Map.of()));
        final String oversizedSuffix = FtRequestBodyEmitter.idBodySuffix(metadata,
            SeedRows.values(metadata, 1, Map.of(oversizedField, '"' + "X".repeat(OVERSIZED_LENGTH) + '"')));
        return method
            .addStatement(TWO_ITEM_RETURN, openWithPrefix(), validSuffix + "," + FtRequestBodyEmitter.idBodyPrefix(),
                oversizedSuffix + ITEMS_CLOSE)
            .build();
    }

    private static String openWithPrefix() {

        return ITEMS_OPEN + FtRequestBodyEmitter.idBodyPrefix();
    }

    /**
     * Adds the statements storing two sample rows and declaring {@code firstId} and {@code secondId}: through the
     * output port when the application creates rows, straight into the store otherwise.
     *
     * @param method   the method under construction.
     * @param metadata the entity metadata.
     * @param hasSave  whether the application creates rows.
     * @param target   where the rows are written.
     */
    static void persistTwoRows(
        final MethodSpec.Builder method, final EntityMetadata metadata, final boolean hasSave,
        final SeedTarget target) {

        final String simpleName = metadata.entitySimpleName();
        final CodeBlock first = SeedRows.entity(builderType(metadata), simpleName, 0);
        final CodeBlock second = SeedRows.entity(builderType(metadata), simpleName, 1);

        if (hasSave) {

            final String repositoryField = repositoryFieldName(simpleName);
            method.addStatement("final $T firstId = $N.save($L).getId()", metadata.idType(), repositoryField,
                SeedExpression.mapIfNeeded(first, target.mapSeed()));
            method.addStatement("final $T secondId = $N.save($L).getId()", metadata.idType(), repositoryField,
                SeedExpression.mapIfNeeded(second, target.mapSeed()));
            return;
        }
        FtStoreSeeding.storeAs(method, target.store(), "firstEntity", FtStoreSeeding.Row.of(metadata, first));
        FtStoreSeeding.storeAs(method, target.store(), "secondEntity", FtStoreSeeding.Row.of(metadata, second));
        method.addStatement("final $T firstId = firstEntity.getId()", metadata.idType())
            .addStatement("final $T secondId = secondEntity.getId()", metadata.idType());
    }

    private static MethodSpec intMethod(final String name, final int value) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $L", value)
            .build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }

    private static ClassName builderType(final EntityMetadata metadata) {

        return ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);
    }
}
