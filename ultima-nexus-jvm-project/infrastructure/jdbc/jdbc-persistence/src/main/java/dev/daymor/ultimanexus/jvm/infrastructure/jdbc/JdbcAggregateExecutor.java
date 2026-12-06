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

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Executes the framework's aggregate surface against a Spring Data JDBC
 * table.
 *
 * <p>
 * This is the one surface the JDBC backend composes as SQL. Spring Data
 * JDBC's {@code Query} API models filtering, sorting, and pagination — the
 * filtered find and count surfaces go through it, and
 * {@link JdbcQueryExecutor} owns those — but it has no grouping or
 * aggregate-function vocabulary, so grouping is written out directly.
 * Keeping that in its own class is what stops the paging executor from also
 * carrying a SQL writer.
 * </p>
 *
 * <p>
 * Composition is injection-safe by construction:
 * {@link JdbcAggregateSqlBuilder} resolves every table and column name
 * through the mapping metadata and rejects a field naming no mapped
 * property, while {@link JdbcFilterSql} binds every filter value as a named
 * parameter. No request-supplied text reaches the statement.
 * </p>
 *
 * {@snippet :
 *
 * JdbcAggregateExecutor executor = new JdbcAggregateExecutor(jdbc, mappedEntity);
 *
 * List<Map<String, Object>> rows = executor.aggregate(aggregate, FilterRequest.empty());
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcQueryExecutor
 * @since  0.9.0
 */
public final class JdbcAggregateExecutor {

    /** The named-parameter operations the statement is run through. */
    private final NamedParameterJdbcOperations jdbc;

    /** Supplies the mapping metadata for table and column names. */
    private final Supplier<RelationalPersistentEntity<?>> mappedEntity;

    /** Whether the rows a soft delete hid are left out of every group. */
    private final boolean visibleOnly;

    /** The tenancy confining a tenant-scoped entity's groups to the current tenant's rows. */
    private final JdbcTenancy tenancy;

    /** The relationships a filter path may start at. */
    private final RelationshipFilters relationships;

    /** The related rows and owners the relationships are resolved with. */
    private final RelationshipFilters.Lookups lookups;

    /**
     * Creates an executor bound to the operations and mapped entity whose
     * table is grouped.
     *
     * @param jdbcOperations the named-parameter operations.
     * @param entity         supplies the mapped entity for table and column
     *                       names, resolved on first use.
     */
    public JdbcAggregateExecutor(
        final NamedParameterJdbcOperations jdbcOperations, final Supplier<RelationalPersistentEntity<?>> entity) {

        this(jdbcOperations, entity, false, JdbcTenancy.none(), RelationshipFilters.builder().build(),
            RelationshipFilters.Lookups.NONE);
    }

    private JdbcAggregateExecutor(
        final NamedParameterJdbcOperations jdbcOperations, final Supplier<RelationalPersistentEntity<?>> entity,
        final boolean confinedToVisible, final JdbcTenancy confinement, final RelationshipFilters registered,
        final RelationshipFilters.Lookups related) {

        this.jdbc = jdbcOperations;
        this.mappedEntity = entity;
        this.visibleOnly = confinedToVisible;
        this.tenancy = confinement;
        this.relationships = registered;
        this.lookups = related;
    }

    /**
     * Creates an executor over a soft-deleting table that leaves the soft-deleted rows out of every group.
     *
     * <p>
     * The visibility predicate is joined to the whole filter as a conjunct, so a total over the table never
     * counts a row the ordinary reads hide.
     * </p>
     *
     * {@snippet :
     *
     * JdbcAggregateExecutor executor = JdbcAggregateExecutor.confinedToVisible(jdbc, mappedEntity);
     * }
     *
     * @param  jdbcOperations the named-parameter operations.
     * @param  entity         supplies the mapped entity for table and column names, resolved on first use.
     * @return                the executor.
     */
    public static JdbcAggregateExecutor confinedToVisible(
        final NamedParameterJdbcOperations jdbcOperations, final Supplier<RelationalPersistentEntity<?>> entity) {

        return new JdbcAggregateExecutor(jdbcOperations, entity, true, JdbcTenancy.none(),
            RelationshipFilters.builder().build(), RelationshipFilters.Lookups.NONE);
    }

    /**
     * Returns this executor confining a tenant-scoped entity's groups to the current tenant's rows.
     *
     * <p>
     * Without it the executor refuses a tenant-scoped entity rather than total every tenant's rows.
     * </p>
     *
     * {@snippet :
     *
     * JdbcAggregateExecutor executor = new JdbcAggregateExecutor(jdbc, mappedEntity).confinedTo(tenancy);
     * }
     *
     * @param  confinement the tenancy of the entity.
     * @return             the confined executor.
     */
    public JdbcAggregateExecutor confinedTo(final JdbcTenancy confinement) {

        return new JdbcAggregateExecutor(jdbc, mappedEntity, visibleOnly, confinement, relationships, lookups);
    }

    /**
     * Returns this executor answering a filter that reaches through a relationship ({@code company.name}).
     *
     * <p>
     * The related rows are looked up first, as {@link JdbcQueryExecutor} does, so an aggregate is grouped over exactly
     * the rows the same filter lists.
     * </p>
     *
     * {@snippet :
     *
     * JdbcAggregateExecutor executor = new JdbcAggregateExecutor(jdbc, mappedEntity)
     *     .resolving(RelationshipFilters.builder().toOne("company").build(), lookups);
     * }
     *
     * @param  registered the relationships a filter path may start at.
     * @param  related    the related rows and owners they are resolved with.
     * @return            the executor resolving them.
     */
    public JdbcAggregateExecutor resolving(
        final RelationshipFilters registered, final RelationshipFilters.Lookups related) {

        return new JdbcAggregateExecutor(jdbc, mappedEntity, visibleOnly, tenancy, registered, related);
    }

    /**
     * Groups the filtered rows and applies the requested aggregate
     * projections.
     *
     * @param  aggregate the grouping and projections asked for.
     * @param  filter    the framework filter request.
     * @return           one row per group, keyed by response key.
     */
    public List<Map<String, Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        final RelationalPersistentEntity<?> mapped = mappedEntity.get();
        return run(mapped, aggregate,
            confined(mapped, JdbcFilterSql.render(mapped, relationships.resolve(filter, lookups))));
    }

    /**
     * Groups and aggregates the rows matching the filter among those a
     * subject may reach.
     *
     * <p>
     * The owner predicate is joined to the whole filter as a conjunct, so an
     * aggregate over an owned entity totals only the caller's rows — a sum or
     * a count over every subject's rows would disclose what the narrowed
     * reads withhold.
     * </p>
     *
     * {@snippet :
     *
     * List<Map<String, Object>> mine = executor.aggregate(aggregate, filter, scope, ownedRows);
     * }
     *
     * @param  aggregate the grouping and projections asked for.
     * @param  filter    the framework filter request.
     * @param  scope     the rows the subject may reach.
     * @param  rows      the owned-row access deciding which rows are in scope.
     * @return           one map per group, keyed by the response names.
     */
    public List<Map<String, Object>> aggregate(
        final AggregateRequest aggregate, final FilterRequest filter, final OwnershipScope scope,
        final JdbcOwnedRows<?> rows) {

        final RelationalPersistentEntity<?> mapped = mappedEntity.get();
        return run(mapped, aggregate, confined(mapped,
            rows.restrict(JdbcFilterSql.render(mapped, relationships.resolve(filter, lookups)), mapped, scope)));
    }

    private JdbcFilterSql confined(final RelationalPersistentEntity<?> mapped, final JdbcFilterSql rendered) {

        if (visibleOnly) {

            return tenancy.restrict(rendered.visibleOnly(mapped), mapped);
        }
        return tenancy.restrict(rendered, mapped);
    }

    private List<Map<String, Object>> run(
        final RelationalPersistentEntity<?> mapped, final AggregateRequest aggregate, final JdbcFilterSql rendered) {

        final String sql = new JdbcAggregateSqlBuilder(mapped).build(aggregate, rendered.whereClause());
        return jdbc.queryForList(sql, rendered.parameters());
    }
}
