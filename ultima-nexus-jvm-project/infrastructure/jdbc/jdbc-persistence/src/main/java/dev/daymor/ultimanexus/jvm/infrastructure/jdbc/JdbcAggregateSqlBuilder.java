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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Builds the {@code SELECT … GROUP BY} statement backing the framework's
 * aggregate surface for the Spring Data JDBC backend.
 *
 * <p>
 * Spring Data JDBC's {@code Query} API models filtering, sorting, and
 * pagination but has no grouping or aggregate-function vocabulary, so the
 * aggregate surface is the one place this backend composes SQL directly.
 * Every identifier that reaches the statement is resolved through the
 * mapping metadata first: a group-by path or projection field that names no
 * mapped property is rejected, so the column and table names written into
 * the SQL come from the entity mapping rather than from the request. Values
 * never reach the statement at all — the filter is bound separately.
 * </p>
 *
 * {@snippet :
 *
 * String sql = new JdbcAggregateSqlBuilder(mappedEntity).build(aggregate, "capacity > :p0");
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcQueryExecutor
 * @since  0.9.0
 */
final class JdbcAggregateSqlBuilder {

    /** Initial builder capacity — a grouped select comfortably exceeds the default 16. */
    private static final int SQL_INITIAL_CAPACITY = 256;

    /** The SQL alias keyword joining an expression to its response key. */
    private static final String AS = " AS ";

    /** The mapped entity supplying the table and column names. */
    private final RelationalPersistentEntity<?> entity;

    /**
     * Creates a builder bound to the mapped entity whose table is grouped.
     *
     * @param mappedEntity the mapped entity supplying table and column names.
     */
    JdbcAggregateSqlBuilder(final RelationalPersistentEntity<?> mappedEntity) {

        this.entity = mappedEntity;
    }

    /**
     * Builds the aggregate statement for the request.
     *
     * @param  aggregate             the grouping and projections asked for.
     * @param  whereClause           the already-bound filter predicate, or
     *                               {@code null} for no filter.
     * @return                       the SQL statement.
     * @throws InvalidInputException when a field names no mapped property.
     */
    String build(final AggregateRequest aggregate, final String whereClause) {

        final List<String> selects = new ArrayList<>();
        final List<String> groups = new ArrayList<>();

        for (final String path: aggregate.groupBy()) {

            final String column = column(path);
            selects.add(column + AS + SqlIdentifiers.quoted(path.replace('.', '_')));
            groups.add(column);
        }

        for (final AggregateProjection projection: aggregate.projections()) {

            selects.add(projectionExpression(projection) + AS + SqlIdentifiers.quoted(projection.responseKey()));
        }
        final StringBuilder sql = new StringBuilder(SQL_INITIAL_CAPACITY).append("SELECT ")
            .append(String.join(", ", selects))
            .append(" FROM ")
            .append(SqlIdentifiers.quoted(entity.getTableName().getReference()));

        if (!whereClause.isEmpty()) {

            sql.append(" WHERE ").append(whereClause);
        }

        if (!groups.isEmpty()) {

            sql.append(" GROUP BY ").append(String.join(", ", groups));
        }
        return sql.toString();
    }

    private String projectionExpression(final AggregateProjection projection) {

        final String function = projection.function().wireName().toUpperCase(Locale.ROOT);

        if (!projection.function().requiresField() && projection.field() == null) {

            return function + "(*)";
        }
        return function + "(" + column(projection.field()) + ")";
    }

    // The request's field paths are untrusted input, so each one is resolved through the mapping
    // metadata and rejected when it names no mapped property; only the mapping's own column name is
    // ever written into the statement.
    private String column(final String path) {

        final RelationalPersistentProperty property = entity.getPersistentProperty(path);

        if (property == null) {

            throw new InvalidInputException("Unknown aggregate field: " + path);
        }
        return SqlIdentifiers.quoted(property.getColumnName().getReference());
    }
}
