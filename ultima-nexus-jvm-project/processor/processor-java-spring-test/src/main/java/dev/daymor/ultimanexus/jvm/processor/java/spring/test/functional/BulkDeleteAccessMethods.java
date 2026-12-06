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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTBulkDeleteByIdsTest} template-method overrides on a
 * generated {@code {Entity}FT} for an entity exposing a body-driven
 * bulk-delete-by-ids surface ({@code @Bulk(operations =
 * DELETE_ALL_BY_ID)}) whose id type is {@link java.util.UUID}.
 *
 * <p>
 * The valid-body method persists two rows through the repository and
 * returns the {@code {"items":["<uuid>","<uuid>"]}} envelope of their
 * ids, so the bulk-delete deletes real rows. The unknown-ids body is a
 * fixed non-existent UUID, and the oversized body carries one id past
 * the default per-request item cap so the safety limit rejects it with
 * HTTP 422.
 * </p>
 *
 * <p>
 * The bulk-delete body addresses rows by identifier, not by entity
 * shape, so no writable scalar is required — the only constraint is a
 * {@code UUID} id, the type the fixed unknown / oversized id literals
 * are formatted for. An entity with a non-{@code UUID} id is not sampled
 * here and relies on a hand-written bulk-delete FT.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkDeleteAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** {@code java.util.UUID} — the only id type sampled by this suite. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** Number of rows the valid-body method persists and then deletes. */
    private static final int VALID_ITEM_COUNT = 2;

    /** Number of unknown ids in the unknown-id body — each is a SKIPPED (successful) outcome. */
    private static final int UNKNOWN_ID_COUNT = 1;

    /**
     * Item count carried by the oversized body — one past the default
     * {@code BulkProperties.DEFAULT_MAX_ITEMS} (100) per-request cap so
     * the safety limit rejects the request before any row is touched.
     */
    private static final int OVERSIZED_ITEM_COUNT = 101;

    /** A non-existent UUID literal for the unknown-id body. */
    private static final String UNKNOWN_ID = "00000000-0000-0000-0000-000000000000";

    /** Opening of the {@code {"items":["<id>"...]}} bulk-delete envelope (before the first quoted id). */
    private static final String ENVELOPE_OPEN = "{\"items\":[\"";

    /** Closing of the {@code {"items":["<id>"...]}} bulk-delete envelope (after the last quoted id). */
    private static final String ENVELOPE_CLOSE = "\"]}";

    /** Separator between two quoted ids inside the bulk-delete envelope. */
    private static final String ID_SEPARATOR = "\",\"";

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    private BulkDeleteAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the bulk-delete-by-ids suite should be mixed in.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the suite applies
     */
    static boolean applies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.bulk().hasBulkDeleteByIds() && UUID_TYPE.equals(metadata.idType());
    }

    /**
     * Returns the bulk-delete suite the entity mixes in.
     *
     * <p>
     * An entity declaring row ownership refuses a bulk delete naming an unknown
     * id as a whole rather than skipping it — skipping it while refusing another
     * subject's id would tell the two apart — so it mixes in the owned suite.
     * </p>
     *
     * @param  metadata the entity metadata
     * @return          the suite interface
     */
    static ClassName suite(final EntityMetadata metadata) {

        if (metadata.owned()) {

            return SpringTestClassNames.FT_OWNED_BULK_DELETE_BY_IDS_TEST;
        }
        return SpringTestClassNames.FT_BULK_DELETE_BY_IDS_TEST;
    }

    /**
     * Adds the bulk-delete-by-ids template-method overrides to the
     * builder when the suite applies; otherwise leaves it untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!applies(metadata, flags)) {

            return;
        }
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + "TestDataBuilder");

        typeBuilder.addMethod(createValidBulkDeleteBodyMethod(builderType, metadata.entitySimpleName()));
        typeBuilder.addMethod(bodyMethod("getBulkDeleteBodyWithUnknownIds", envelope(UNKNOWN_ID)));
        typeBuilder.addMethod(bodyMethod("getOversizedBulkDeleteBody", oversizedEnvelope()));

        if (!metadata.owned()) {

            typeBuilder.addMethod(intMethod("getExpectedUnknownIdCount", UNKNOWN_ID_COUNT));
        }

        // FTBulkSaveTest and FTBulkDeleteByIdsTest both declare a getExpectedValidItemCount() hook with the same
        // two-item contract, so when both suites are mixed in BulkSaveAccessMethods already supplies the single
        // implementation that satisfies both — emitting it again here would be a duplicate-method compile error.
        if (!BulkSaveAccessMethods.applies(metadata, flags)) {

            typeBuilder.addMethod(intMethod("getExpectedValidItemCount", VALID_ITEM_COUNT));
        }
    }

    private static MethodSpec createValidBulkDeleteBodyMethod(final ClassName builderType, final String simpleName) {

        final String repositoryField = repositoryFieldName(simpleName);

        return MethodSpec.methodBuilder("createValidBulkDeleteBody")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("final $T firstId = $N.save($L).getId()", UUID_TYPE, repositoryField,
                SeedRows.entity(builderType, simpleName, 0))
            .addStatement("final $T secondId = $N.save($L).getId()", UUID_TYPE, repositoryField,
                SeedRows.entity(builderType, simpleName, 1))
            .addStatement("return $S + firstId + $S + secondId + $S", ENVELOPE_OPEN, ID_SEPARATOR, ENVELOPE_CLOSE)
            .build();
    }

    private static String envelope(final String id) {

        return ENVELOPE_OPEN + id + ENVELOPE_CLOSE;
    }

    private static String oversizedEnvelope() {

        final StringBuilder body = new StringBuilder(ENVELOPE_OPEN);

        for (int index = 0; index < OVERSIZED_ITEM_COUNT; index++) {

            if (index > 0) {

                body.append(ID_SEPARATOR);
            }
            body.append(syntheticId(index));
        }
        return body.append(ENVELOPE_CLOSE).toString();
    }

    private static String syntheticId(final int index) {

        return String.format("00000000-0000-0000-0000-%012d", index + 1);
    }

    private static MethodSpec bodyMethod(final String name, final String body) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, body)
            .build();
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
}
