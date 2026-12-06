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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.r2dbc.spi.Row;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.StatementMapper;
import org.springframework.data.r2dbc.dialect.DialectResolver;
import org.springframework.data.r2dbc.dialect.R2dbcDialect;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory;

/**
 * Executes the framework's aggregate surface reactively against a Spring Data
 * R2DBC table.
 *
 * <p>
 * The reactive peer of the blocking relational aggregate executors. Spring Data
 * R2DBC's statement mapper renders the grouped select (see
 * {@link R2dbcAggregateSelect}) and translates the filter's {@link Criteria} into
 * bound parameters exactly as the filtered find and count do, so the aggregate
 * narrows on the same predicate as {@code /count}. No request-supplied text
 * reaches the statement, and every filter value is bound rather than written into
 * it.
 * </p>
 *
 * <p>
 * Each result row is keyed like the blocking surface's: a group-by path under its
 * own name, a projection under its
 * {@linkplain AggregateProjection#responseKey() response key}.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcAggregateExecutor<SaleEntity> executor = new R2dbcAggregateExecutor<>(template, SaleEntity.class);
 *
 * Flux<Map<String, Object>> rows = executor.aggregate(aggregate, FilterRequest.empty());
 * }
 *
 * @param  <E> the mapped entity type whose table is grouped.
 * @author     Malcolm Rozé
 * @see        R2dbcQueryExecutor
 * @since      0.9.0
 */
public final class R2dbcAggregateExecutor<E> {

    /** Runs the grouped statement. */
    private final DatabaseClient databaseClient;

    /** Builds the grouped statement for the mapped entity. */
    private final R2dbcAggregateSelect select;

    /** The criteria every grouped row must also satisfy, such as the soft-delete restriction; empty for none. */
    private final Criteria standing;

    /** The relationships a filter path may start at. */
    private final R2dbcRelationships relationships;

    /** The tenancy of the template, stated in the SQL the executor renders itself. */
    private final R2dbcTenancy tenancy;

    /** The mapped entity the statements address. */
    private final RelationalPersistentEntity<?> mapped;

    /**
     * Creates an executor bound to a template and mapped entity type.
     *
     * @param entityTemplate the reactive Spring Data entry point.
     * @param entityClass    the mapped entity class whose table is grouped.
     */
    public R2dbcAggregateExecutor(final R2dbcEntityOperations entityTemplate, final Class<E> entityClass) {

        this(entityTemplate, entityClass, Criteria.empty());
    }

    /**
     * Creates an executor that groups only the rows satisfying a standing criteria.
     *
     * <p>
     * The criteria is conjoined to every grouped statement, whether the caller passed a filter or a criteria it
     * composed, so a total never counts a row the restriction hides — a soft-deleted one.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcAggregateExecutor<SaleEntity> executor
     *     = new R2dbcAggregateExecutor<>(template, SaleEntity.class, R2dbcSoftDelete.visible());
     * }
     *
     * @param entityTemplate the reactive Spring Data entry point.
     * @param entityClass    the mapped entity class whose table is grouped.
     * @param standingFilter the criteria every grouped row must also satisfy.
     */
    public R2dbcAggregateExecutor(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Criteria standingFilter) {

        this(entityTemplate, entityClass, standingFilter, R2dbcRelationships.none());
    }

    /**
     * Creates an executor that also answers a filter reaching through a relationship ({@code company.name}), so an
     * aggregate is grouped over exactly the rows the same filter lists.
     *
     * {@snippet :
     *
     * R2dbcAggregateExecutor<TrackEntity> executor
     *     = new R2dbcAggregateExecutor<>(template, TrackEntity.class, Criteria.empty(), relationships);
     * }
     *
     * @param entityTemplate the reactive entity template.
     * @param entityClass    the mapped entity class whose table is grouped.
     * @param standingFilter the criteria every row must also satisfy.
     * @param related        the relationships a filter path may start at and their related rows.
     */
    public R2dbcAggregateExecutor(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Criteria standingFilter,
        final R2dbcRelationships related) {

        R2dbcTenancy.requireConfined(entityTemplate, entityClass);
        this.relationships = related;
        this.standing = standingFilter;
        this.tenancy = R2dbcTenancy.of(entityTemplate);
        this.mapped = entityTemplate.getConverter().getMappingContext().getRequiredPersistentEntity(entityClass);
        this.databaseClient = entityTemplate.getDatabaseClient();
        final R2dbcDialect dialect = DialectResolver.getDialect(databaseClient.getConnectionFactory());
        this.select = new R2dbcAggregateSelect(entityTemplate.getConverter(),
            StatementMapper.create(dialect, entityTemplate.getConverter()), dialect.getIdentifierProcessing(),
            entityClass);
    }

    /**
     * Groups the rows matching the filter and applies the requested projections.
     *
     * @param  aggregate the grouping and projections asked for.
     * @param  filter    the framework filter request.
     * @return           a publisher emitting one named-value row per group; it
     *                   signals {@link InvalidInputException} when the request
     *                   defines no projection or names an unmapped field.
     */
    public Flux<Map<String, @Nullable Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        return Flux.defer(() -> relationships.resolve(filter, databaseClient)
            .flatMapMany(resolved -> run(aggregate, RelationalCriteriaFactory.toCriteria(resolved))));
    }

    /**
     * Groups the rows matching a criteria the caller composed.
     *
     * <p>
     * The generated adapter of an owned entity uses this: it supplies the filter
     * already joined to the caller's owner predicate, so the totals cover only the
     * rows the caller may read.
     * </p>
     *
     * {@snippet :
     *
     * Flux<Map<String, Object>> mine = executor.aggregateMatching(aggregate, narrowedCriteria);
     * }
     *
     * @param  aggregate the grouping and projections asked for.
     * @param  criteria  the criteria to match.
     * @return           a publisher emitting one named-value row per group.
     */
    public Flux<Map<String, @Nullable Object>> aggregateMatching(
        final AggregateRequest aggregate, final Criteria criteria) {

        return Flux.defer(() -> run(aggregate, criteria));
    }

    private Flux<Map<String, @Nullable Object>> run(final AggregateRequest aggregate, final Criteria criteria) {

        if (aggregate.isEmpty()) {

            return Flux.error(new InvalidInputException("aggregate request must define at least one projection"));
        }
        // The statement is rendered here, not through the entity operations, so it states the tenant itself.
        return tenancy.criteria(mapped).flatMapMany(tenant -> {

            final R2dbcAggregateSelect.Statement statement = select.build(aggregate,
                RelationalConjunction.conjoin(RelationalConjunction.conjoin(criteria, standing), tenant));
            final List<String> keys = statement.keys();

            return databaseClient.sql(statement.operation()).map((row, metadata) -> toRow(row, keys)).all();
        });
    }

    private static Map<String, @Nullable Object> toRow(final Row row, final List<String> keys) {

        final Map<String, @Nullable Object> values = new LinkedHashMap<>(keys.size());

        for (int index = 0; index < keys.size(); index++) {

            values.put(keys.get(index), row.get(index));
        }
        return Collections.unmodifiableMap(values);
    }
}
