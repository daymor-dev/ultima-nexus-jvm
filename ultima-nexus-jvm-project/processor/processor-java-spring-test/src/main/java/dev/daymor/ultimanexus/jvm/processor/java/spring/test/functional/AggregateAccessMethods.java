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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTAggregateTest} template-method overrides on a
 * generated {@code {Entity}FT} for a {@code @Queryable(aggregate =
 * true)} entity that exposes a seedable {@code @Groupable} field.
 *
 * <p>
 * The generated {@code seedAggregateDataset()} persists four rows
 * whose group-by field takes the first resolved value on two of them
 * and the second on the other two — two distinct group buckets summing
 * to four. When a separate plain {@code String} filterable scalar is
 * available the rows also carry a {@code "Match"}-prefixed value on
 * three of them and {@code "Other"} on the fourth, so a
 * {@code <field>StartsWith=Match} filter narrows the buckets to a
 * total of three. The generated {@code aggregateScenario()} pins those
 * counts.
 * </p>
 *
 * <p>
 * A blocking entity is seeded through its repository or entity manager; a
 * reactive one has neither, so its rows are posted to the application's own
 * create endpoint and the seed waits until the aggregate reports all four.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AggregateAccessMethods {

    /** Suffix of the generated Spring Data repository bean. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Suffix appended to the {@code TestDataBuilder} factory class. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    /** Total rows the seed persists — the scalar {@code count()} expectation. */
    private static final long TOTAL_ROWS = 4L;

    /** Distinct group values across the seed — the {@code ?groupBy} bucket-count expectation. */
    private static final long DISTINCT_GROUPS = 2L;

    /** Rows selected by the {@code StartsWith} filter — the composition expectation. */
    private static final long FILTERED_ROWS = 3L;

    /** Filter value carried by the first three seeded rows (the prefix-match anchor). */
    private static final String MATCH_PREFIX = "Match";

    /** Filter value carried by the fourth seeded row (outside the prefix). */
    private static final String OTHER_VALUE = "Other";

    /** The filter values the four seeded rows carry, in seeding order. */
    private static final List<String> FILTER_VALUES
        = List.of(MATCH_PREFIX + "A", MATCH_PREFIX + "B", MATCH_PREFIX + "C", OTHER_VALUE);

    /** Statement posting one seeded row through the application's own create endpoint. */
    private static final String POST_ROW
        = "requestClient().post().uri(getBasePath()).contentType($T.APPLICATION_JSON).body($S)"
            + ".exchange().expectStatus().is2xxSuccessful()";

    /**
     * Statement polling the scalar aggregate until every seeded row is visible: a reactive create
     * answers before its commit is guaranteed visible to the next pooled connection.
     */
    private static final String AWAIT_SEEDED_ROWS
        = "$T.await().atMost($T.ofSeconds(10)).pollInterval($T.ofMillis(50)).untilAsserted(() -> "
            + "requestClient().get().uri(getBasePath() + $S).exchange().expectStatus().isOk()"
            + ".expectBody().jsonPath($S).isEqualTo($L))";

    private AggregateAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the aggregate suite should be mixed in.
     *
     * @param  flags the resolved surface flags
     * @param  plan  the resolved aggregate plan, or {@code null}
     * @return       {@code true} when the suite applies
     */
    static boolean applies(final ControllerSurfaceFlags flags, @Nullable final AggregatePlan plan) {

        return flags.queries().hasAggregate() && flags.reads().hasFindAll() && plan != null;
    }

    /**
     * Returns whether the filter-composition suite should be mixed in: the aggregate suite applies and the entity
     * exposes a filterable scalar to compose the aggregate with.
     *
     * @param  flags the resolved surface flags
     * @param  plan  the resolved aggregate plan, or {@code null}
     * @return       {@code true} when the suite applies
     */
    static boolean filterCompositionApplies(final ControllerSurfaceFlags flags, @Nullable final AggregatePlan plan) {

        return plan != null && applies(flags, plan) && plan.filterField() != null;
    }

    /**
     * Adds the aggregate template-method overrides to the builder when
     * the suite applies; otherwise leaves the builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param plan        the resolved aggregate plan, or {@code null}
     * @param store       the store the rows are written into when the application creates none
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        @Nullable final AggregatePlan plan, final FtStoreSeeding.Store store) {

        if (!applies(flags, plan)) {

            return;
        }
        final ClassName builderType
            = ClassName.get(metadata.entityTypeName().packageName(), metadata.entitySimpleName() + BUILDER_SUFFIX);

        typeBuilder.addMethod(seedAggregateDatasetMethod(builderType, metadata, plan, flags, store));
        typeBuilder.addMethod(aggregateScenarioMethod(plan));
    }

    private static MethodSpec seedAggregateDatasetMethod(
        final ClassName builderType, final EntityMetadata metadata, final AggregatePlan plan,
        final ControllerSurfaceFlags flags, final FtStoreSeeding.Store store) {

        final String simpleName = metadata.entitySimpleName();

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("seedAggregateDataset").addModifiers(Modifier.PUBLIC).returns(void.class);
        final boolean hasSave = flags.writes().hasSave();

        if (hasSave && metadata.adapterPlan().seededOverHttp()) {

            persistViaHttp(method, metadata, plan);
            return method.build();
        }
        final List<CodeBlock> rows = rowBuilders(builderType, simpleName, plan);

        if (hasSave) {

            persistViaRepository(method, simpleName, rows);
        } else {

            // The application creates no row, so the rows go straight into the store the suite cleans.
            FtStoreSeeding.storeAll(method, store,
                rows.stream().map(row -> FtStoreSeeding.Row.of(metadata, row)).toList());
        }
        return method.build();
    }

    private static
        List<CodeBlock> rowBuilders(final ClassName builderType, final String simpleName, final AggregatePlan plan) {

        final List<CodeBlock> groupValues
            = List.of(plan.groupValueOne(), plan.groupValueOne(), plan.groupValueTwo(), plan.groupValueTwo());
        final List<CodeBlock> rows = new ArrayList<>(groupValues.size());

        for (int index = 0; index < groupValues.size(); index++) {

            rows.add(
                rowBuilder(builderType, simpleName, plan, index, groupValues.get(index), FILTER_VALUES.get(index)));
        }
        return rows;
    }

    // A reactive entity has no blocking repository and no entity manager, so its store is reachable only
    // through the running application: each row is a real POST carrying the group and filter values the
    // scenario expects, and the seed waits until the aggregate itself sees every row.
    private static
        void persistViaHttp(final MethodSpec.Builder method, final EntityMetadata metadata, final AggregatePlan plan) {

        final List<String> groupValues
            = List.of(plan.groupWireOne(), plan.groupWireOne(), plan.groupWireTwo(), plan.groupWireTwo());

        for (int index = 0; index < groupValues.size(); index++) {

            method.addStatement(POST_ROW, SpringTestClassNames.MEDIA_TYPE,
                SeedRows.body(metadata, index, rowOverrides(plan, groupValues.get(index), index)));
        }
        method.addStatement(AWAIT_SEEDED_ROWS, SpringTestClassNames.AWAITILITY, SpringTestClassNames.DURATION,
            SpringTestClassNames.DURATION, "/aggregate?aggregate=count()", "$[0].count", TOTAL_ROWS);
    }

    // The scenario fixes the group and filter values; every unique field outside them is varied per row by the seed
    // itself, or the second POST would violate the constraint and the dataset would be a row short of every count.
    private static
        Map<String, String> rowOverrides(final AggregatePlan plan, final String groupValue, final int index) {

        final Map<String, String> overrides = new LinkedHashMap<>();
        overrides.put(plan.groupByField(), quoted(groupValue));
        final String filterField = plan.filterField();

        if (filterField != null) {

            overrides.put(filterField, quoted(FILTER_VALUES.get(index)));
        }
        return overrides;
    }

    private static String quoted(final String value) {

        return '"' + value + '"';
    }

    private static void persistViaRepository(
        final MethodSpec.Builder method, final String simpleName, final List<CodeBlock> rows) {

        final String repositoryField = repositoryFieldName(simpleName);

        for (final CodeBlock row: rows) {

            method.addStatement("$N.save($L)", repositoryField, row);
        }
    }

    private static CodeBlock rowBuilder(
        final ClassName builderType, final String simpleName, final AggregatePlan plan, final int index,
        final CodeBlock groupValue, final String filterValue) {

        final CodeBlock.Builder row = CodeBlock.builder()
            .add("$L.toBuilder().$N($L)", SeedRows.entity(builderType, simpleName, index), plan.groupByField(),
                groupValue);

        if (plan.filterField() != null) {

            row.add(".$N($S)", plan.filterField(), filterValue);
        }
        return row.add(".build()").build();
    }

    private static MethodSpec aggregateScenarioMethod(final AggregatePlan plan) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("aggregateScenario")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringTestClassNames.FT_AGGREGATE_SCENARIO);

        if (plan.filterField() == null) {

            method.addStatement("return new $T($S, $LL, $LL, null, 0L)", SpringTestClassNames.FT_AGGREGATE_SCENARIO,
                plan.groupByField(), TOTAL_ROWS, DISTINCT_GROUPS);
        } else {

            method.addStatement("return new $T($S, $LL, $LL, $S, $LL)", SpringTestClassNames.FT_AGGREGATE_SCENARIO,
                plan.groupByField(), TOTAL_ROWS, DISTINCT_GROUPS, plan.filterField() + "StartsWith=" + MATCH_PREFIX,
                FILTERED_ROWS);
        }
        return method.build();
    }

    private static String repositoryFieldName(final String simpleName) {

        return NamingConventions.decapitalize(simpleName) + REPOSITORY_SUFFIX;
    }
}
