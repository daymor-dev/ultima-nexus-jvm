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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.data.r2dbc.convert.R2dbcConverter;
import org.springframework.data.r2dbc.core.StatementMapper;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.sql.Expression;
import org.springframework.data.relational.core.sql.Expressions;
import org.springframework.data.relational.core.sql.IdentifierProcessing;
import org.springframework.data.relational.core.sql.SimpleFunction;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import org.springframework.data.relational.core.sql.Table;
import org.springframework.r2dbc.core.PreparedOperation;
import org.springframework.r2dbc.core.binding.BindTarget;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Builds the grouped {@code SELECT} behind {@link R2dbcAggregateExecutor}.
 *
 * <p>
 * Spring Data R2DBC's statement mapper renders the projections and binds the
 * filter's {@link Criteria} exactly as the filtered find and count do. It has no
 * grouping vocabulary, so the {@code GROUP BY} clause is appended to the mapped
 * statement. Every column the statement names is resolved through the mapping
 * metadata first (a to-one relationship, which the entity keeps transient,
 * resolves to the foreign-key column mapped beside it), and a group-by path or projection field naming no mapped
 * property is refused, so no request-supplied text reaches the statement.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcAggregateSelect.Statement statement = select.build(aggregate, criteria);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcAggregateExecutor
 * @since  0.9.0
 */
final class R2dbcAggregateSelect {

    /** The SQL keyword joining the grouped columns to the mapped statement. */
    private static final String GROUP_BY = " GROUP BY ";

    /** The column-list separator of the appended grouping clause. */
    private static final String COLUMN_SEPARATOR = ", ";

    /** The suffix a generated entity's foreign-key field carries after its relationship's name. */
    private static final String REFERENCE_KEY_SUFFIX = "Id";

    /** Supplies the mapping metadata of the entity. */
    private final R2dbcConverter converter;

    /** Maps the filtered select onto the database's SQL. */
    private final StatementMapper statementMapper;

    /** Renders an identifier the way the database expects it. */
    private final IdentifierProcessing identifierProcessing;

    /** The mapped entity class whose table is grouped. */
    private final Class<?> entityType;

    /**
     * Creates a select builder for one mapped entity.
     *
     * @param mappingConverter the converter supplying the mapping metadata.
     * @param mapper           the dialect's statement mapper.
     * @param identifiers      the dialect's identifier rendering.
     * @param entityClass      the mapped entity class whose table is grouped.
     */
    R2dbcAggregateSelect(
        final R2dbcConverter mappingConverter, final StatementMapper mapper, final IdentifierProcessing identifiers,
        final Class<?> entityClass) {

        this.converter = mappingConverter;
        this.statementMapper = mapper;
        this.identifierProcessing = identifiers;
        this.entityType = entityClass;
    }

    /**
     * Builds the grouped statement for the request.
     *
     * @param  aggregate             the grouping and projections asked for;
     *                               must define at least one projection.
     * @param  criteria              the criteria to match.
     * @return                       the statement and the response key of
     *                               each selected column, in select order.
     * @throws InvalidInputException when a field names no mapped property.
     */
    Statement build(final AggregateRequest aggregate, final Criteria criteria) {

        final RelationalPersistentEntity<?> entity
            = converter.getMappingContext().getRequiredPersistentEntity(entityType);
        final StatementMapper mapper = statementMapper.forType(entityType);
        final StatementMapper.SelectSpec select = mapper.createSelect(entity.getQualifiedTableName());
        final Table table = select.getTable();
        final List<Expression> projections = new ArrayList<>();
        final List<String> keys = new ArrayList<>();
        final List<String> groups = new ArrayList<>();

        for (final String path: aggregate.groupBy()) {

            final SqlIdentifier column = column(entity, path);
            projections.add(table.column(column).as(SqlIdentifier.quoted(path)));
            keys.add(path);
            groups.add(table.getName().toSql(identifierProcessing) + '.' + column.toSql(identifierProcessing));
        }

        for (final AggregateProjection projection: aggregate.projections()) {

            final String key = projection.responseKey();
            projections.add(projectionExpression(entity, table, projection).as(SqlIdentifier.quoted(key)));
            keys.add(key);
        }
        final StatementMapper.SelectSpec projected = select.withProjection(projections);
        final StatementMapper.SelectSpec filtered;

        if (criteria.isEmpty()) {

            filtered = projected;
        } else {

            filtered = projected.withCriteria(criteria);
        }
        return new Statement(grouped(mapper.getMappedObject(filtered), groups), keys);
    }

    private static SimpleFunction projectionExpression(
        final RelationalPersistentEntity<?> entity, final Table table, final AggregateProjection projection) {

        final String function = projection.function().wireName().toUpperCase(Locale.ROOT);
        final String field = projection.field();

        if (field == null) {

            return SimpleFunction.create(function, List.of(Expressions.just("*")));
        }
        return SimpleFunction.create(function, List.of(table.column(column(entity, field))));
    }

    // The request's field paths are untrusted input, so each one is resolved through the mapping
    // metadata and refused when it names no mapped property; only the mapping's own column name is
    // ever written into the statement.
    private static SqlIdentifier column(final RelationalPersistentEntity<?> entity, final String path) {

        final RelationalPersistentProperty property = mappedProperty(entity, path);

        if (property == null || property.isEmbedded()) {

            throw new InvalidInputException("Unknown aggregate field: " + path);
        }
        return property.getColumnName();
    }

    // A generated entity keeps a to-one relationship transient and maps its foreign key as the plain field
    // named after it with an "Id" suffix, so a path naming the relationship resolves to that key's column.
    private static
        RelationalPersistentProperty mappedProperty(final RelationalPersistentEntity<?> entity, final String path) {

        final RelationalPersistentProperty property = entity.getPersistentProperty(path);

        if (property == null) {

            return entity.getPersistentProperty(path + REFERENCE_KEY_SUFFIX);
        }
        return property;
    }

    private static PreparedOperation<?> grouped(final PreparedOperation<?> select, final List<String> groups) {

        if (groups.isEmpty()) {

            return select;
        }
        return new GroupedStatement(select, GROUP_BY + String.join(COLUMN_SEPARATOR, groups));
    }

    /**
     * The statement to run and the response key of each column it selects.
     *
     * @param operation the prepared statement, filter values bound.
     * @param keys      the response key of each selected column, in select order.
     */
    record Statement(PreparedOperation<?> operation, List<String> keys) {

        /**
         * Copies the keys so the statement cannot change after it is built.
         *
         * @param operation the prepared statement, filter values bound.
         * @param keys      the response key of each selected column, in select order.
         */
        Statement {

            keys = List.copyOf(keys);
        }
    }

    /**
     * The mapped select with the grouping clause appended.
     *
     * <p>
     * The statement mapper renders no {@code ORDER BY}, {@code LIMIT} or lock here,
     * so the mapped statement ends with its {@code WHERE} clause and the grouping
     * clause can follow it directly; the bindings stay those the mapper produced.
     * </p>
     */
    private static final class GroupedStatement implements PreparedOperation<Object> {

        /** The mapped select statement. */
        private final PreparedOperation<?> select;

        /** The rendered grouping clause, leading space included. */
        private final String groupBy;

        /**
         * Creates the grouped statement.
         *
         * @param mappedSelect   the mapped select statement.
         * @param groupingClause the rendered grouping clause, leading space included.
         */
        GroupedStatement(final PreparedOperation<?> mappedSelect, final String groupingClause) {

            this.select = mappedSelect;
            this.groupBy = groupingClause;
        }

        @Override
        public Object getSource() {

            return select.getSource();
        }

        @Override
        public void bindTo(final BindTarget target) {

            select.bindTo(target);
        }

        @Override
        public String toQuery() {

            return select.toQuery() + groupBy;
        }
    }
}
