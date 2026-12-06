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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateFunction;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Renders the framework's aggregate surface as one jOOQ grouping statement.
 *
 * <p>
 * Each projection becomes a jOOQ aggregate field keyed by its response key;
 * the group-by paths become {@code GROUP BY} columns that are also selected so
 * each row identifies its group. Kept apart from {@link JooqQueryExecutor},
 * which owns paging, because grouping shares nothing with it but the table
 * and the condition scoping the rows.
 * </p>
 *
 * {@snippet :
 *
 * List<Map<String, Object>> rows = JooqAggregation.aggregate(dsl, Tables.NOTE, aggregate, condition);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor
 * @since  0.9.0
 */
final class JooqAggregation {

    private JooqAggregation() {

        // Not instantiable
    }

    /**
     * Computes the aggregation over the rows matching the condition,
     * returning one result map per group (a single map when there is no
     * grouping).
     *
     * @param  dsl       the jOOQ entry point.
     * @param  table     the generated table the rows are read from.
     * @param  aggregate the aggregate request (projections + group-by).
     * @param  condition the condition scoping the rows.
     * @return           one result map per group.
     */
    static List<Map<String, Object>> aggregate(
        final DSLContext dsl, final Table<? extends Record> table, final AggregateRequest aggregate,
        final Condition condition) {

        final List<Field<?>> selectFields = new ArrayList<>();
        final List<Field<?>> groupFields = new ArrayList<>();

        for (final String path: aggregate.groupBy()) {

            final Field<?> field = field(table, path);
            selectFields.add(field);
            groupFields.add(field);
        }

        for (final AggregateProjection projection: aggregate.projections()) {

            selectFields.add(aggregateField(table, projection));
        }
        return dsl.select(selectFields).from(table).where(condition).groupBy(groupFields).fetchMaps();
    }

    private static Field<?> aggregateField(final Table<? extends Record> table, final AggregateProjection projection) {

        final String key = projection.responseKey();
        final String fieldName = projection.field();

        if (fieldName == null) {

            return DSL.count().as(key);
        }
        return project(field(table, fieldName), projection.function(), key);
    }

    private static <T> Field<?> project(final Field<T> field, final AggregateFunction function, final String key) {

        return switch (function) {

            case COUNT -> DSL.count(field).as(key);
            case SUM -> DSL.sum(field.coerce(BigDecimal.class)).as(key);
            case AVG -> DSL.avg(field.coerce(BigDecimal.class)).as(key);
            case MIN -> DSL.min(field).as(key);
            case MAX -> DSL.max(field).as(key);
        };
    }

    private static Field<?> field(final Table<? extends Record> table, final String name) {

        final Field<?> resolved = table.field(name);

        if (resolved == null) {

            throw new InvalidInputException("Unknown aggregate field '" + name + "' on table " + table.getName() + '.');
        }
        return resolved;
    }
}
