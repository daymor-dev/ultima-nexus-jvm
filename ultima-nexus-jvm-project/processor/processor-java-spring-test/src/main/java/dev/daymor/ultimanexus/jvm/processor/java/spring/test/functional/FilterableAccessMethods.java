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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTFilterableFindAllTest} template-method overrides
 * on a generated {@code {Entity}FT} for a
 * {@code @Queryable(filterable = true)} entity that exposes at least
 * one plain {@code String} filter field.
 *
 * <p>
 * The generated {@code seedFilterDataset()} persists three rows whose
 * chosen {@code String} field takes the values {@code "Filteralpha"},
 * {@code "Filterbeta"} and {@code "Other"}; the generated
 * {@code filterScenario()} pins the per-operator match counts that
 * dataset produces. The total-count JSON path follows the collection
 * wire shape — {@code $.page.totalElements} for a HAL
 * {@code PagedModel}, {@code $.totalElementsOrNull} for a raw page.
 * </p>
 *
 * <p>
 * A field may be curated to a narrower operator set than its type
 * default (for example {@code @Filter(operators = {EQ, STARTS_WITH})}).
 * {@link FilterableSuiteGates} reads the chosen field's resolved operator
 * allowlist and mixes in a per-operator suite for each operator the field
 * exposes, so no operator test exists for a query parameter the controller
 * ignores.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FilterableAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Chosen-field value carried by the first seeded row (prefix-match anchor). */
    private static final String ALPHA_VALUE = "Filteralpha";

    /** Chosen-field value carried by the second seeded row (prefix-match anchor). */
    private static final String BETA_VALUE = "Filterbeta";

    /** Chosen-field value carried by the third seeded row (equality anchor). */
    private static final String OTHER_VALUE = "Other";

    /** Prefix shared by the first two seeded rows. */
    private static final String PREFIX_VALUE = "Filter";

    /** Raw-page JSON path to the optional total-element count. */
    private static final String RAW_TOTAL_PATH = "$.totalElementsOrNull";

    /** HAL {@code PagedModel} JSON path to the total-element count. */
    private static final String HAL_TOTAL_PATH = "$.page.totalElements";

    /** Codegen format saving one builder-varied row through the repository. */
    private static final String SAVE_VARIED_ROW = "$N.save($L)";

    /** Statement posting one varied row through the application's own create endpoint. */
    private static final String POST_VARIED_ROW
        = "requestClient().post().uri(getBasePath()).contentType($T.APPLICATION_JSON).body($L)"
            + ".exchange().expectStatus().is2xxSuccessful()";

    /** The {@code java.lang.String} type name — chosen-field eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    private FilterableAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the filterable suite should be mixed in.
     *
     * <p>
     * The suite needs a filterable {@code findAll} and a plain
     * {@code String} scalar field that exposes the {@code EQ} operator
     * — the equality anchor the dataset is built around. A field
     * curated away from {@code EQ} cannot anchor the matrix, so the
     * resolver skips it.
     * </p>
     *
     * @param  metadata    the entity metadata
     * @param  flags       the resolved surface flags
     * @param  queryConfig the resolved query block
     * @return             {@code true} when the suite applies
     */
    static boolean applies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final QueryConfig queryConfig) {

        return flags.queries().hasFilterable()
            && flags.reads().hasFindAll()
            && resolvePlan(metadata, queryConfig) != null;
    }

    /**
     * Adds the filterable template-method overrides to the builder
     * when the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param queryConfig the resolved query block
     * @param target      where the seeded rows are written
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final QueryConfig queryConfig, final SeedTarget target) {

        if (!applies(metadata, flags, queryConfig)) {

            return;
        }
        final FilterFieldPlan plan = requirePlan(metadata, queryConfig);
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + "TestDataBuilder");

        typeBuilder.addMethod(
            seedFilterDatasetMethod(builderType, metadata, plan.fieldName(), flags.writes().hasSave(), target));
        typeBuilder.addMethod(filterScenarioMethod(plan.fieldName(), flags.behaviour().isHateoasEnabled()));
    }

    private static FilterFieldPlan requirePlan(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final FilterFieldPlan plan = resolvePlan(metadata, queryConfig);

        if (plan == null) {

            throw new IllegalStateException("filterable suite requires a plain String field exposing EQ");
        }
        return plan;
    }

    // The owner is never the anchor: every seeded row carries the caller as owner, so no filter on it can tell
    // rows apart, and a row created with another owner is refused.
    static @Nullable FilterFieldPlan resolvePlan(final EntityMetadata metadata, final QueryConfig queryConfig) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (isPlainStringScalar(property)
                && property.operators().contains(PropertyOperatorCategoriser.EQ)
                && !(metadata.owned() && metadata.ownership().ownerProperty().equals(property.dottedPath()))) {

                return new FilterFieldPlan(property.dottedPath(),
                    property.operators().contains(PropertyOperatorCategoriser.NEQ),
                    property.operators().contains(PropertyOperatorCategoriser.STARTS_WITH),
                    property.operators().contains(PropertyOperatorCategoriser.IN),
                    property.operators().contains(PropertyOperatorCategoriser.I_CONTAINS),
                    property.operators().contains(PropertyOperatorCategoriser.NOT_CONTAINS));
            }
        }
        return null;
    }

    private static boolean isPlainStringScalar(final QueryableProperty property) {

        return property.shapeKind() == QueryableProperty.ShapeKind.SCALAR
            && STRING_TYPE.equals(property.javaType())
            && property.dottedPath().indexOf('.') < 0;
    }

    private static MethodSpec seedFilterDatasetMethod(
        final ClassName builderType, final EntityMetadata metadata, final String field, final boolean hasSave,
        final SeedTarget target) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedFilterDataset").addModifiers(Modifier.PUBLIC).returns(void.class);

        if (hasSave && metadata.adapterPlan().seededOverHttp()) {

            persistViaHttp(method, metadata, field);
        } else if (hasSave) {

            persistViaRepository(method, builderType, metadata, field, target.mapSeed());
        } else {

            persistViaStore(method, builderType, metadata, field, target.store());
        }
        return method.build();
    }

    // A reactive entity has no blocking repository and no entity manager, so its store is reachable
    // only through the running application: each varied row is a real POST, with the filtered field
    // overridden in the request body so the three rows differ exactly as the scenario expects.
    private static
        void persistViaHttp(final MethodSpec.Builder method, final EntityMetadata metadata, final String field) {

        final List<String> values = List.of(ALPHA_VALUE, BETA_VALUE, OTHER_VALUE);

        for (int row = 0; row < values.size(); row++) {

            final String body = SeedRows.body(metadata, row, Map.of(field, '"' + values.get(row) + '"'));
            method.addStatement(POST_VARIED_ROW, SpringTestClassNames.MEDIA_TYPE,
                OwnedParentAccessMethods.named(metadata, CodeBlock.of("$S", body)));
        }
    }

    private static void persistViaRepository(
        final MethodSpec.Builder method, final ClassName builderType, final EntityMetadata metadata, final String field,
        final boolean mapSeed) {

        final String simpleName = metadata.entitySimpleName();
        final String repositoryField = repositoryFieldName(simpleName);
        final List<String> values = List.of(ALPHA_VALUE, BETA_VALUE, OTHER_VALUE);

        for (int row = 0; row < values.size(); row++) {

            method
                .addStatement(SAVE_VARIED_ROW, repositoryField,
                    SeedExpression
                        .mapIfNeeded(
                            SeedExpression.withStoredParents(
                                variedRow(builderType, metadata, field, row, values.get(row)), builderType, metadata),
                            mapSeed));
        }
    }

    // Row `row` of the seed, so every unique field is distinct per row, with the filtered field set to the value
    // the scenario expects of it.
    private static CodeBlock variedRow(
        final ClassName builderType, final EntityMetadata metadata, final String field, final int row,
        final String value) {

        return CodeBlock.of("$L.toBuilder().$N($S).build()",
            SeedRows.entity(builderType, metadata.entitySimpleName(), row), field, value);
    }

    // The application creates no row, so the varied rows go straight into the store the suite cleans.
    private static void persistViaStore(
        final MethodSpec.Builder method, final ClassName builderType, final EntityMetadata metadata, final String field,
        final FtStoreSeeding.Store store) {

        final List<FtStoreSeeding.Row> rows = new ArrayList<>();

        final List<String> values = List.of(ALPHA_VALUE, BETA_VALUE, OTHER_VALUE);

        for (int row = 0; row < values.size(); row++) {

            final CodeBlock seed = variedRow(builderType, metadata, field, row, values.get(row));
            rows.add(FtStoreSeeding.Row.of(metadata, SeedExpression.withStoredParents(seed, builderType, metadata)));
        }
        FtStoreSeeding.storeAll(method, store, rows);
    }

    private static MethodSpec filterScenarioMethod(final String field, final boolean hateoas) {

        String totalPath = RAW_TOTAL_PATH;

        if (hateoas) {

            totalPath = HAL_TOTAL_PATH;
        }
        return MethodSpec.methodBuilder("filterScenario")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_FILTER_SCENARIO)
            .addStatement("return new $T(new $T($S, $S, $S, $T.of($S, $S), $S), new $T(1L, 2L, 2L, 2L, 3L))",
                SpringTestClassNames.FT_FILTER_SCENARIO, SpringTestClassNames.FT_FILTER_ANCHORS, field, OTHER_VALUE,
                PREFIX_VALUE, ClassName.get("java.util", "List"), ALPHA_VALUE, OTHER_VALUE, totalPath,
                SpringTestClassNames.FT_FILTER_COUNTS)
            .build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }

    /**
     * The chosen filterable {@code String} field and which operators
     * its resolved allowlist exposes.
     *
     * @param fieldName                  the chosen field's dotted path (a top-level
     *                                   scalar name).
     * @param hasNeq                     whether the field exposes {@code NEQ}.
     * @param hasStartsWith              whether the field exposes {@code STARTS_WITH}.
     * @param hasIn                      whether the field exposes {@code IN}.
     * @param hasCaseInsensitiveContains whether the field exposes {@code I_CONTAINS}.
     * @param hasNotContains             whether the field exposes {@code NOT_CONTAINS}.
     */
    record FilterFieldPlan(
        String fieldName, boolean hasNeq, boolean hasStartsWith, boolean hasIn, boolean hasCaseInsensitiveContains,
        boolean hasNotContains) {}
}
