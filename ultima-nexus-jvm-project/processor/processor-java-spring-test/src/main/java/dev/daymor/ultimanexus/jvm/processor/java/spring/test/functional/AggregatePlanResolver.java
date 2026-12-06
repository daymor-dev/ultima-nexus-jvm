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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.querying.PropertyOperatorCategoriser;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Resolves an {@link AggregatePlan} for the {@code FTAggregateTest}
 * mixin: the {@code @Groupable} field to group by, two distinct seed
 * values spanning it, and an optional filterable scalar the
 * composition test narrows by.
 *
 * <p>
 * The group-by field must be seedable with two distinct deterministic
 * values: a plain {@code String} scalar (seeded with two literals) or
 * an {@code enum} exposing at least two constants (seeded with its
 * first two constants, resolved through the source environment). When no
 * groupable field meets that bar the plan is {@code null} and the
 * aggregate suite is skipped.
 * </p>
 *
 * <p>
 * The filter-composition anchor is a separate plain {@code String}
 * filterable scalar exposing {@code STARTS_WITH}, distinct from the
 * group-by field so the seed can vary both independently. When none
 * exists (or the only candidate is the group-by field itself) the plan
 * carries a {@code null} filter field and the composition test is
 * skipped.
 * </p>
 *
 * <p>
 * A field the seed varies per row to satisfy a unique rule is never the
 * group-by field: the scenario stores two rows per group, which such a field
 * cannot hold.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AggregatePlanResolver {

    /** First seed value for a {@code String} group-by field. */
    private static final String STRING_GROUP_VALUE_ONE = "GroupAlpha";

    /** Second seed value for a {@code String} group-by field. */
    private static final String STRING_GROUP_VALUE_TWO = "GroupBeta";

    /** The {@code java.lang.String} type — group / filter eligibility check. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** Codegen format rendering an enum constant reference ({@code Status.ACTIVE}). */
    private static final String ENUM_CONSTANT_FORMAT = "$T.$L";

    /** Minimum distinct group values the seed needs to produce more than one bucket. */
    private static final int MIN_DISTINCT_GROUPS = 2;

    private AggregatePlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the aggregate plan, or {@code null} when the entity has
     * no seedable groupable field.
     *
     * @param  queryConfig the resolved query block
     * @param  environment the source environment — used to enumerate
     *                     enum constants for an enum group-by field
     * @param  distinct    the fields every seeded row varies, which no two
     *                     rows of a group can share
     * @return             the plan, or {@code null}
     */
    public static @Nullable AggregatePlan resolve(
        final QueryConfig queryConfig, final SourceEnvironment environment, final Set<String> distinct) {

        if (!queryConfig.aggregateEnabled()) {

            return null;
        }
        final GroupByPlan groupBy = resolveGroupBy(queryConfig, environment, distinct);

        if (groupBy == null) {

            return null;
        }
        final String filterField = resolveFilterField(queryConfig, groupBy.fieldName());
        return new AggregatePlan(groupBy.fieldName(), groupBy.valueOne(), groupBy.valueTwo(), groupBy.wireOne(),
            groupBy.wireTwo(), filterField);
    }

    private static @Nullable GroupByPlan resolveGroupBy(
        final QueryConfig queryConfig, final SourceEnvironment environment, final Set<String> distinct) {

        for (final String field: queryConfig.groupable()) {

            final QueryableProperty property = findProperty(queryConfig, field);

            if (property == null || distinct.contains(field)) {

                continue;
            }
            final GroupByPlan plan = planFor(property, environment);

            if (plan != null) {

                return plan;
            }
        }
        return null;
    }

    private static @Nullable
        GroupByPlan planFor(final QueryableProperty property, final SourceEnvironment environment) {

        if (STRING_TYPE.equals(property.javaType())) {

            return new GroupByPlan(property.dottedPath(), CodeBlock.of("$S", STRING_GROUP_VALUE_ONE),
                CodeBlock.of("$S", STRING_GROUP_VALUE_TWO), STRING_GROUP_VALUE_ONE, STRING_GROUP_VALUE_TWO);
        }
        return enumPlanFor(property, environment);
    }

    private static @Nullable
        GroupByPlan enumPlanFor(final QueryableProperty property, final SourceEnvironment environment) {

        if (!(property.javaType() instanceof final ClassName enumType)) {

            return null;
        }
        final List<String> constants = EnumConstantLookup.of(enumType, environment);

        if (constants.size() < MIN_DISTINCT_GROUPS) {

            return null;
        }
        final String first = constants.get(0);
        final String second = constants.get(1);
        return new GroupByPlan(property.dottedPath(), CodeBlock.of(ENUM_CONSTANT_FORMAT, enumType, first),
            CodeBlock.of(ENUM_CONSTANT_FORMAT, enumType, second), first, second);
    }

    private static @Nullable String resolveFilterField(final QueryConfig queryConfig, final String groupByField) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (isPlainStringScalar(property)
                && !property.dottedPath().equals(groupByField)
                && property.operators().contains(PropertyOperatorCategoriser.STARTS_WITH)) {

                return property.dottedPath();
            }
        }
        return null;
    }

    private static boolean isPlainStringScalar(final QueryableProperty property) {

        return property.shapeKind() == QueryableProperty.ShapeKind.SCALAR
            && STRING_TYPE.equals(property.javaType())
            && property.dottedPath().indexOf('.') < 0;
    }

    private static @Nullable QueryableProperty findProperty(final QueryConfig queryConfig, final String field) {

        for (final QueryableProperty property: queryConfig.properties()) {

            if (property.dottedPath().equals(field)) {

                return property;
            }
        }
        return null;
    }

    private record GroupByPlan(
        String fieldName, CodeBlock valueOne, CodeBlock valueTwo, String wireOne, String wireTwo) {}
}
