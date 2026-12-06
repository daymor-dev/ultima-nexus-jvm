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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.AggregatePlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional.AggregatePlanResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Resolves the {@link QueryBenchmarkPlan} for a queryable entity — the concrete
 * read-endpoint request strings the generated performance benchmark exercises.
 *
 * <p>
 * The plan mirrors the request shapes the generated functional test proves: the
 * filter and count benchmarks target the first plain {@code String} scalar the
 * entity exposes for filtering (using {@code STARTS_WITH} when available, else
 * {@code EQ}), and the aggregate benchmark groups by the same field the functional
 * aggregate suite groups by (resolved via {@link AggregatePlanResolver}). Each
 * request string is only produced when the entity opts into that surface, so the
 * benchmark exercises exactly the query paths the application serves.
 * </p>
 *
 * {@snippet :
 *
 * QueryBenchmarkPlan plan = QueryBenchmarkPlanResolver.resolve(queryConfig, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    QueryBenchmarkPlan
 * @since  0.9.0
 */
public final class QueryBenchmarkPlanResolver {

    /** The value prefix seeded rows carry — the prefix the filter benchmark matches. */
    private static final String SEED_PREFIX = "Bench";

    /** The page-window suffix appended to the filtered find-all query. */
    private static final String PAGE_WINDOW = "&page=1&size=20";

    /** The {@code String} type used to identify a plain textual scalar. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The empty plan — no query benchmark applies. */
    private static final QueryBenchmarkPlan NONE = new QueryBenchmarkPlan(null, null, null, null, SEED_PREFIX);

    private QueryBenchmarkPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the query-benchmark plan.
     *
     * @param  queryConfig the resolved {@code @Queryable} block
     * @param  environment the source environment used to resolve the aggregate
     *                     group-by field
     * @return             the resolved plan, never {@code null} — its fields are
     *                     {@code null} where the surface is absent
     */
    public static QueryBenchmarkPlan resolve(final QueryConfig queryConfig, final SourceEnvironment environment) {

        final String filterField = resolveFilterField(queryConfig);
        String filteredFindAll = null;
        String filteredCount = null;

        if (filterField != null) {

            final String filterParam = filterQueryParam(queryConfig, filterField);
            filteredFindAll = "?" + filterParam + PAGE_WINDOW;

            if (queryConfig.countEnabled()) {

                filteredCount = "/count?" + filterParam;
            }
        }
        final String aggregate = resolveAggregateQuery(queryConfig, environment);

        if (filteredFindAll == null && filteredCount == null && aggregate == null) {

            return NONE;
        }
        return new QueryBenchmarkPlan(filteredFindAll, aggregate, filteredCount, filterField, SEED_PREFIX);
    }

    private static @Nullable
        String resolveAggregateQuery(final QueryConfig queryConfig, final SourceEnvironment environment) {

        final AggregatePlan aggregatePlan = AggregatePlanResolver.resolve(queryConfig, environment, Set.of());

        if (aggregatePlan == null) {

            return null;
        }
        return "/aggregate?aggregate=count()&groupBy=" + aggregatePlan.groupByField();
    }

    private static @Nullable String resolveFilterField(final QueryConfig queryConfig) {

        if (!queryConfig.filterEnabled()) {

            return null;
        }

        for (final QueryableProperty property: queryConfig.properties()) {

            if (isPlainStringScalar(property) && property.operators().contains(PropertyOperatorCategoriser.EQ)) {

                return property.dottedPath();
            }
        }
        return null;
    }

    private static String filterQueryParam(final QueryConfig queryConfig, final String field) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (property.dottedPath().equals(field)
                && property.operators().contains(PropertyOperatorCategoriser.STARTS_WITH)) {

                return field + "StartsWith=" + SEED_PREFIX;
            }
        }
        return field + "=" + SEED_PREFIX;
    }

    private static boolean isPlainStringScalar(final QueryableProperty property) {

        return property.shapeKind() == QueryableProperty.ShapeKind.SCALAR
            && STRING_TYPE.equals(property.javaType())
            && property.dottedPath().indexOf('.') < 0;
    }
}
