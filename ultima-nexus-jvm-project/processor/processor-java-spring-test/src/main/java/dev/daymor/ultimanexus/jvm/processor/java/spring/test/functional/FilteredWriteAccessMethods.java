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

import java.util.List;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;

/**
 * Emits the predicate-driven filtered-write template-method overrides
 * ({@code FTFilteredUpdateTest} / {@code FTFilteredPatchTest} /
 * {@code FTFilteredDeleteTest}) on a generated {@code {Entity}FT} for an
 * entity exposing at least one filtered-write surface
 * ({@code @Bulk(operations = {UPDATE_FILTERED, PATCH_FILTERED,
 * DELETE_FILTERED})}) and a plain {@code String} field that exposes the
 * {@code STARTS_WITH} operator.
 *
 * <p>
 * The three filtered-write FT interfaces share a {@code
 * createMatchingRowsAndReturnFilterQuery()} hook (persist two rows whose
 * chosen {@code String} field starts with a fixed prefix, then return
 * the {@code <field>StartsWith=<prefix>} fragment) and a {@code
 * getExpectedAffectedRowCount()} hook (two). Those shared hooks are
 * emitted once; the per-operation body hooks
 * ({@code getValidUpdateTemplateBody}, {@code getValidMergePatchBody},
 * {@code getValidJsonPatchBody}) are emitted only for the surfaces the
 * entity actually exposes.
 * </p>
 *
 * <p>
 * The suite is skipped for an entity with no plain {@code String} field
 * exposing {@code STARTS_WITH} — the prefix query cannot be built — and
 * such an entity relies on a hand-written filtered-write FT.
 * </p>
 *
 * <p>
 * A filtered write gives every matching row the same values, which no two rows
 * can share in a field a unique rule constrains. The chosen field is therefore
 * one no unique rule needs varied when the entity has one; the update suite,
 * whose template carries every field, applies only to an entity with no unique
 * rule at all, and the patch suite only when the patched field is not unique.
 * Their unfiltered peers follow the same gates.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FilteredWriteAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Prefix shared by the two seeded matching rows and used in the filter query. */
    private static final String MATCH_PREFIX = "Filter";

    /** Chosen-field value carried by both seeded rows (both start with {@link #MATCH_PREFIX}). */
    private static final String MATCH_VALUE = "Filtermatch";

    /** A second distinct matching value so the two seeded rows are not identical. */
    private static final String OTHER_MATCH_VALUE = "Filterother";

    /** Replacement value the update / patch template writes onto every matching row. */
    private static final String RENAMED_VALUE = "Renamed";

    /** Number of rows the seed persists and the filter is expected to match. */
    private static final int MATCH_COUNT = 2;

    /** Component-name suffix for the prefix-match operator. */
    private static final String STARTS_WITH_SUFFIX = "StartsWith";

    /** Codegen format of one builder-varied row. */
    private static final String VARIED_ROW = "$L.toBuilder().$N($S).build()";

    /** JavaPoet template for a delegating {@code return} of a string literal. */
    private static final String RETURN_S = "return $S";

    /** The {@code java.lang.String} type name — chosen-field eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    private FilteredWriteAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether any filtered-write suite should be mixed in.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             {@code true} when a filtered-write suite applies
     */
    static boolean applies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        return hasAnyFilteredWrite(flags) && resolveField(metadata, queryConfig) != null;
    }

    /**
     * Returns whether the filtered-update suites apply: a template replacing
     * every matching row cannot keep a unique field distinct between them.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             {@code true} when the filtered-update suites apply
     */
    static boolean updateApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        return applies(metadata, flags, queryConfig)
            && flags.bulk().hasFilteredUpdate()
            && UniqueSeedFields.of(metadata).isEmpty();
    }

    /**
     * Returns whether the filtered-patch suites apply: the patch writes one
     * value onto every matching row, which a unique field cannot take twice.
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             {@code true} when the filtered-patch suites apply
     */
    static boolean patchApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        return applies(metadata, flags, queryConfig)
            && flags.bulk().hasFilteredPatch()
            && !UniqueSeedFields.fieldNames(metadata).contains(resolveField(metadata, queryConfig));
    }

    private static boolean hasAnyFilteredWrite(final ControllerSurfaceFlags flags) {

        return flags.bulk().hasFilteredUpdate() || flags.bulk().hasFilteredPatch() || flags.bulk().hasFilteredDelete();
    }

    /**
     * Adds the filtered-write template-method overrides to the builder
     * when a filtered-write suite applies; otherwise leaves the builder
     * untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param queryConfig the resolved query block
     * @param target      where the matching rows are seeded
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final SeedTarget target) {

        if (!applies(metadata, flags, queryConfig)) {

            return;
        }
        final String field = requireField(metadata, queryConfig);
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + "TestDataBuilder");

        typeBuilder.addMethod(createMatchingRowsMethod(builderType, metadata, field, flags.writes().hasSave(), target));
        typeBuilder.addMethod(longMethod("getExpectedAffectedRowCount", MATCH_COUNT));

        if (flags.bulk().hasFilteredDelete()) {

            typeBuilder.addMethod(bodyMethod("getFilteredOrderField", field));
        }

        if (updateApplies(metadata, flags, queryConfig)) {

            typeBuilder.addMethod(bodyMethod("getValidUpdateTemplateBody", replacementObject(metadata, field)));
        }

        // FTPatchByIdTest and FTFilteredPatchTest both declare getValidMergePatchBody() / getValidJsonPatchBody().
        // When the single-resource patch suite is also mixed in, PatchAccessMethods already supplies the one
        // implementation that satisfies both interfaces, so emitting them again here would be a duplicate-method
        // compile error.
        if (patchApplies(metadata, flags, queryConfig) && !PatchAccessMethods.applies(metadata, flags)) {

            typeBuilder.addMethod(bodyMethod("getValidMergePatchBody", mergeObject(field)));
            typeBuilder.addMethod(bodyMethod("getValidJsonPatchBody", jsonPatchArray(field)));
        }
    }

    private static String requireField(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final String field = resolveField(metadata, queryConfig);

        if (field == null) {

            throw new IllegalStateException("filtered-write suite requires a plain String field exposing STARTS_WITH");
        }
        return field;
    }

    // A field no unique rule varies comes first: only such a field can take one value on every matching row.
    private static @Nullable String resolveField(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final Set<String> varied = UniqueSeedFields.fieldNames(metadata);
        @Nullable
        String fallback = null;

        for (final QueryableProperty property: queryConfig.properties()) {

            if (isPlainStringScalar(property)
                && property.operators().contains(PropertyOperatorCategoriser.STARTS_WITH)) {

                if (!varied.contains(property.dottedPath())) {

                    return property.dottedPath();
                }

                if (fallback == null) {

                    fallback = property.dottedPath();
                }
            }
        }
        return fallback;
    }

    private static boolean isPlainStringScalar(final QueryableProperty property) {

        return property.shapeKind() == QueryableProperty.ShapeKind.SCALAR
            && STRING_TYPE.equals(property.javaType())
            && property.dottedPath().indexOf('.') < 0;
    }

    private static MethodSpec createMatchingRowsMethod(
        final ClassName builderType, final EntityMetadata metadata, final String field, final boolean hasSave,
        final SeedTarget target) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("createMatchingRowsAndReturnFilterQuery")
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class);
        final String simpleName = metadata.entitySimpleName();
        final List<CodeBlock> rows
            = List.of(CodeBlock.of(VARIED_ROW, SeedRows.entity(builderType, simpleName, 0), field, MATCH_VALUE),
                CodeBlock.of(VARIED_ROW, SeedRows.entity(builderType, simpleName, 1), field, OTHER_MATCH_VALUE));

        if (hasSave) {

            final String repositoryField = repositoryFieldName(simpleName);

            for (final CodeBlock row: rows) {

                method.addStatement("$N.save($L)", repositoryField, SeedExpression.mapIfNeeded(row, target.mapSeed()));
            }
        } else {

            // The application creates no row, so the rows go straight into the store the suite cleans.
            FtStoreSeeding.storeAll(method, target.store(),
                rows.stream().map(row -> FtStoreSeeding.Row.of(metadata, row)).toList());
        }
        return method.addStatement(RETURN_S, field + STARTS_WITH_SUFFIX + "=" + MATCH_PREFIX).build();
    }

    // A filtered update replaces every matching row with the template, so the template is a whole body:
    // a template naming only the renamed field would clear every other column, required ones included.
    private static String replacementObject(final EntityMetadata metadata, final String field) {

        final String others = FtRequestBodyEmitter.bodyObjectWithout(metadata, field);
        final String renamed = renamedMember(field);

        if (FtRequestBodyEmitter.EMPTY_JSON_OBJECT.equals(others)) {

            return "{" + renamed + "}";
        }
        return "{" + renamed + "," + others.substring(1);
    }

    private static String mergeObject(final String field) {

        return "{" + renamedMember(field) + "}";
    }

    private static String renamedMember(final String field) {

        return "\"" + field + "\":\"" + RENAMED_VALUE + "\"";
    }

    private static String jsonPatchArray(final String field) {

        return "[{\"op\":\"replace\",\"path\":\"/" + field + "\",\"value\":\"" + RENAMED_VALUE + "\"}]";
    }

    private static MethodSpec bodyMethod(final String name, final String body) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_S, body)
            .build();
    }

    private static MethodSpec longMethod(final String name, final long value) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(long.class)
            .addStatement("return $LL", value)
            .build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}
