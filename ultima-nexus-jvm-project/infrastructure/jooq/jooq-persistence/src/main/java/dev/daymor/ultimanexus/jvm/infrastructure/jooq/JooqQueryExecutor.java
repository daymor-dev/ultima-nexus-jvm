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

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Executes the framework's filtered find and count queries against a
 * generated jOOQ table, building the framework-agnostic {@link Page}
 * result so a generated jOOQ output adapter stays thin.
 *
 * <p>
 * This is the runtime counterpart to the generated
 * {@code {Entity}OutputPort}: the adapter holds one of these per entity
 * and delegates {@code findAll} and {@code count} to it, supplying only
 * the {@link DSLContext}, the generated {@link Table}, and the entity
 * POJO class. The executor translates the {@link FilterRequest} to a
 * jOOQ {@link Condition} through {@link JooqConditionFactory}, applies
 * the {@code Order} as jOOQ {@code SortField}s, paginates either by
 * offset or by keyset cursor, maps each row into the entity POJO with
 * jOOQ's record mapper, and assembles the matching {@link OffsetPage} or
 * {@link CursorPage}. Because it speaks only the framework's neutral
 * pagination contract, the same generated adapter behaves identically to
 * its JPA peer without any ORM involvement.
 * </p>
 *
 * {@snippet :
 *
 * JooqQueryExecutor<AccountEntity> executor = new JooqQueryExecutor<>(dsl, ACCOUNT, AccountEntity.class);
 *
 * Page<AccountEntity> page = executor.findAll(FilterRequest.empty(), query);
 *
 * long total = executor.count(FilterRequest.empty());
 * }
 *
 * @param  <E> the entity POJO type rows are mapped into.
 * @author     Malcolm Rozé
 * @see        JooqConditionFactory
 * @since      0.9.0
 */
public final class JooqQueryExecutor<E> {

    /** The jOOQ entry point. */
    private final DSLContext dsl;

    /** The generated table queries run against. */
    private final Table<? extends Record> table;

    /** The entity POJO class rows are mapped into. */
    private final Class<E> entityType;

    /** Builds this table's ordering and cursor predicates. */
    private final JooqPageOrdering<E> ordering;

    /** The condition every row read must also satisfy, such as the soft-delete restriction; none by default. */
    private final Condition standing;

    /** Supplies the standing condition joined with the current tenant's, built for each statement. */
    private final Supplier<Condition> confinement;

    /** Supplies the current tenant's condition, built for each statement. */
    private final Supplier<Condition> tenantFilter;

    /** Renders a filter request as a condition, after resolving the criteria that reach through a relationship. */
    private final JooqRelationships relationships;

    /**
     * Creates an executor bound to a generated table and entity type.
     *
     * @param dslContext  the jOOQ entry point.
     * @param targetTable the generated table.
     * @param entityClass the entity POJO class rows are mapped into.
     */
    public JooqQueryExecutor(
        final DSLContext dslContext, final Table<? extends Record> targetTable, final Class<E> entityClass) {

        this(dslContext, targetTable, entityClass, DSL.noCondition());
    }

    /**
     * Creates an executor that confines every read to the rows satisfying a standing condition.
     *
     * <p>
     * The standing condition is conjoined to every statement the executor runs — page, count, aggregate and the
     * condition-taking variants alike — so no read path can return a row the restriction hides. The soft-delete
     * restriction, {@code deleted = false}, is the intended use.
     * </p>
     *
     * {@snippet :
     *
     * JooqQueryExecutor<AccountEntity> visibleOnly
     *     = new JooqQueryExecutor<>(dsl, ACCOUNT, AccountEntity.class, ACCOUNT.DELETED.isFalse());
     * }
     *
     * @param dslContext     the jOOQ entry point.
     * @param targetTable    the generated table.
     * @param entityClass    the entity POJO class rows are mapped into.
     * @param standingFilter the condition every row read must also satisfy.
     */
    public JooqQueryExecutor(
        final DSLContext dslContext, final Table<? extends Record> targetTable, final Class<E> entityClass,
        final Condition standingFilter) {

        this(dslContext, targetTable, entityClass, standingFilter, DSL::noCondition, JooqRelationships.none());
    }

    private JooqQueryExecutor(
        final DSLContext dslContext, final Table<? extends Record> targetTable, final Class<E> entityClass,
        final Condition standingFilter, final Supplier<Condition> tenantFilter, final JooqRelationships related) {

        this.dsl = dslContext;
        this.table = targetTable;
        this.entityType = entityClass;
        this.ordering = new JooqPageOrdering<>(targetTable);
        this.standing = standingFilter;
        this.confinement = () -> DSL.and(standingFilter, tenantFilter.get());
        this.tenantFilter = tenantFilter;
        this.relationships = related;
    }

    /**
     * Returns this executor confining every read to the current tenant's rows.
     *
     * <p>
     * The tenant condition is built for each statement, from the tenant bound when it runs, and conjoined with
     * the standing condition to every page, count and aggregate, so no read path of a tenant-scoped table can
     * return another tenant's row. With no tenant bound a read fails with {@code TenantRequiredException}.
     * </p>
     *
     * {@snippet :
     *
     * JooqQueryExecutor<NoteEntity> executor
     *     = new JooqQueryExecutor<>(dsl, NOTE, NoteEntity.class).confinedTo(tenancy, NOTE.TENANT_ID);
     * }
     *
     * @param  tenancy      the tenancy of the table.
     * @param  tenantColumn the table's tenant column.
     * @return              the confined executor.
     */
    public JooqQueryExecutor<E> confinedTo(final JooqTenancy tenancy, final Field<String> tenantColumn) {

        return new JooqQueryExecutor<>(dsl, table, entityType, standing, () -> tenancy.condition(tenantColumn),
            relationships);
    }

    /**
     * Returns this executor answering a filter that reaches through a relationship ({@code album.title}).
     *
     * <p>
     * The related rows are looked up first through {@code related} — which asks the related entity's own output
     * port, so its tenant, owner and soft-delete restriction apply — and the criterion becomes one on this table's
     * own foreign key or identifier, see {@link JooqRelationships}. The page, the cursor, the counts and the
     * aggregate all resolve through it.
     * </p>
     *
     * {@snippet :
     *
     * JooqQueryExecutor<TrackEntity> tracks
     *     = new JooqQueryExecutor<>(dsl, TRACK, TrackEntity.class).resolving(relationships);
     * }
     *
     * @param  related the relationships and the lookups that resolve them.
     * @return         an executor resolving them.
     */
    public JooqQueryExecutor<E> resolving(final JooqRelationships related) {

        return new JooqQueryExecutor<>(dsl, table, entityType, standing, tenantFilter, related);
    }

    /**
     * Counts every row of the table.
     *
     * @return the total row count.
     */
    public long count() {

        return count(FilterRequest.empty());
    }

    /**
     * Counts the rows matching the filter.
     *
     * @param  filter the framework filter request.
     * @return        the matching row count.
     */
    public long count(final FilterRequest filter) {

        return count(relationships.condition(table, filter));
    }

    /**
     * Counts the rows matching the filter within a restriction the caller
     * imposes, such as the rows an owned entity's subject may reach.
     *
     * {@snippet :
     *
     * long mine = executor.count(filter, JooqOwnedRows.scoped(Tables.NOTE.OWNER, scope));
     * }
     *
     * @param  filter      the framework filter request.
     * @param  restriction the condition every counted row must also satisfy.
     * @return             the matching row count.
     */
    public long count(final FilterRequest filter, final Condition restriction) {

        return count(relationships.condition(table, filter, restriction));
    }

    /**
     * Counts the rows matching a condition built by the caller.
     *
     * <p>
     * The relationship surfaces scope a read by a correlated subquery
     * rather than by a framework filter — a linked collection is "the rows
     * whose id appears in the join table", which no {@code FilterRequest}
     * expresses. They build that condition themselves and hand it here.
     * </p>
     *
     * @param  condition the condition scoping the rows.
     * @return           the matching row count.
     */
    public long count(final Condition condition) {

        return dsl.fetchCount(table, DSL.and(condition, confinement.get()));
    }

    /**
     * Computes the aggregation defined by {@code aggregate} over the rows
     * matching {@code filter}, returning one result map per group (a
     * single map when there is no grouping).
     *
     * <p>
     * Each projection becomes a jOOQ aggregate field keyed by its
     * response key; the group-by paths become {@code GROUP BY} columns
     * that are also selected so each row identifies its group. The
     * translation never mentions a JPA entity, so the aggregate surface is
     * as ORM-neutral as the rest of the read side.
     * </p>
     *
     * @param  aggregate the aggregate request (projections + group-by).
     * @param  filter    the framework filter request scoping the rows.
     * @return           one result map per group.
     */
    public List<Map<String, Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        return aggregate(aggregate, filter, DSL.noCondition());
    }

    /**
     * Computes the aggregation over the rows matching the filter within a
     * restriction the caller imposes.
     *
     * <p>
     * An aggregate over an owned entity totals only the rows the subject may
     * reach: a sum or a count over every subject's rows would disclose what
     * the narrowed reads withhold.
     * </p>
     *
     * {@snippet :
     *
     * List<Map<String, Object>> mine
     *     = executor.aggregate(aggregate, filter, JooqOwnedRows.scoped(Tables.NOTE.OWNER, scope));
     * }
     *
     * @param  aggregate   the aggregate request (projections + group-by).
     * @param  filter      the framework filter request scoping the rows.
     * @param  restriction the condition every aggregated row must also
     *                     satisfy.
     * @return             one result map per group.
     */
    public List<Map<String, Object>> aggregate(
        final AggregateRequest aggregate, final FilterRequest filter, final Condition restriction) {

        return JooqAggregation.aggregate(dsl, table, aggregate,
            DSL.and(relationships.condition(table, filter, restriction), confinement.get()));
    }

    /**
     * Finds every row of the table for the given page query, with no
     * filter applied.
     *
     * @param  query the page query (request, order, fetch plan).
     * @return       the matching page.
     */
    public Page<E> findAll(final FindAllQuery<E> query) {

        return findAll(FilterRequest.empty(), query);
    }

    /**
     * Finds the rows matching the filter for the given page query,
     * paginating by offset or keyset cursor as the request specifies.
     *
     * @param  filter the framework filter request.
     * @param  query  the page query (request, order, fetch plan).
     * @return        the matching page.
     */
    public Page<E> findAll(final FilterRequest filter, final FindAllQuery<E> query) {

        return findAll(relationships.condition(table, filter), query, JooqRelationships.fullTextTerm(filter));
    }

    /**
     * Finds the rows matching the filter within a restriction the caller
     * imposes, such as the rows an owned entity's subject may reach.
     *
     * <p>
     * The restriction is joined to the whole filter as a conjunct, so a
     * filter combined with {@code OR} cannot widen it, and the page total
     * counts the same restricted rows the page shows. A relevance sort keeps
     * ranking against the filter's search term.
     * </p>
     *
     * {@snippet :
     *
     * Page<NoteEntity> mine = executor.findAll(filter, JooqOwnedRows.scoped(Tables.NOTE.OWNER, scope), query);
     * }
     *
     * @param  filter      the framework filter request.
     * @param  restriction the condition every returned row must also satisfy.
     * @param  query       the page query (request, order, fetch plan).
     * @return             the matching page.
     */
    public Page<E> findAll(final FilterRequest filter, final Condition restriction, final FindAllQuery<E> query) {

        return findAll(relationships.condition(table, filter, restriction), query,
            JooqRelationships.fullTextTerm(filter));
    }

    /**
     * Finds the rows matching a condition built by the caller, paginating
     * by offset or keyset cursor as the request specifies.
     *
     * <p>
     * Used by the relationship surfaces, which scope a read by a
     * correlated subquery over the join table rather than by a framework
     * filter.
     * </p>
     *
     * @param  condition the condition scoping the rows.
     * @param  query     the page query (request, order, fetch plan).
     * @return           the matching page.
     */
    public Page<E> findAll(final Condition condition, final FindAllQuery<E> query) {

        return findAll(condition, query, null);
    }

    /**
     * Finds the rows matching a condition, ranking them by full-text
     * relevance when the order asks for it.
     *
     * @param  condition  the condition scoping the rows.
     * @param  query      the page query (request, order, fetch plan).
     * @param  searchTerm the term a relevance sort ranks against, or
     *                    {@code null} when the request carries none.
     * @return            the matching page.
     */
    private Page<E> findAll(final Condition condition, final FindAllQuery<E> query, final @Nullable String searchTerm) {

        final PageRequest request = query.request();
        final Condition confined = DSL.and(condition, confinement.get());

        if (request.mode().isCursor()) {

            return cursorPage(confined, query, (CursorPageRequest) request, searchTerm);
        }
        return offsetPage(confined, query, (OffsetPageRequest) request, searchTerm);
    }

    private Page<E> offsetPage(
        final Condition condition, final FindAllQuery<E> query, final OffsetPageRequest request,
        final @Nullable String searchTerm) {

        final List<E> content = dsl.selectFrom(table)
            .where(condition)
            .orderBy(ordering.sortFields(query.order(), searchTerm))
            .limit(request.size())
            .offset((int) request.offset())
            .fetchInto(entityType);

        if (request.requestTotal()) {

            return OffsetPage.of(content, request, dsl.fetchCount(table, condition));
        }
        return OffsetPage.of(content, request);
    }

    private Page<E> cursorPage(
        final Condition condition, final FindAllQuery<E> query, final CursorPageRequest request,
        final @Nullable String searchTerm) {

        final List<String> keyset = ordering.keysetColumns(query.order());
        final Condition seek = ordering.seekCondition(request, query.order());
        final List<Record> rows = dsl.select()
            .from(table)
            .where(DSL.and(condition, seek))
            .orderBy(ordering.cursorSortFields(query.order(), request, searchTerm))
            .limit(request.size())
            .fetch();

        final List<E> content = rows.stream().map(row -> row.into(entityType)).toList();
        final List<PageRequest.Cursor> cursors = rows.stream().map(row -> ordering.cursorFor(row, keyset)).toList();

        if (request.requestTotal()) {

            return CursorPage.of(content, cursors, request, dsl.fetchCount(table, condition));
        }
        return CursorPage.of(content, cursors, request);
    }
}
