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
import java.util.function.Supplier;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.RelationshipFilters;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.FullTextSearch;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.FullTextTerm;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory.Traversal;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalSortFactory;

/**
 * Executes the framework's filtered find and count queries against a
 * Spring Data JDBC table, returning the matching rows so a generated JDBC
 * output adapter stays thin.
 *
 * <p>
 * This is the blocking counterpart to {@code R2dbcQueryExecutor}: the
 * adapter holds one of these per entity and delegates its {@code findAll}
 * and {@code count} to it, supplying only the
 * {@link JdbcAggregateOperations} and the mapped entity class. The executor
 * translates the {@link FilterRequest} to a Spring Data {@link Criteria}
 * through {@link RelationalCriteriaFactory}, applies the {@link Order} as a
 * Spring Data {@code Sort}, and paginates — every step shared with the
 * reactive backend through the relational runtime, because none of it is a
 * driver concern.
 * </p>
 *
 * <p>
 * Both pagination modes the framework's neutral {@link PageRequest} models
 * are supported. An {@link OffsetPageRequest} carries the page size and
 * offset, which map directly onto the {@link Query}'s {@code LIMIT} /
 * {@code OFFSET}. A {@link CursorPageRequest} is translated by
 * {@link RelationalKeysetCriteriaFactory} into the lexicographic keyset
 * predicate that seeks straight to the boundary row — stable under
 * concurrent writes, and free of the deep-page cost {@code OFFSET} pays.
 * </p>
 *
 * {@snippet :
 *
 * JdbcQueryExecutor<AccountEntity> executor = new JdbcQueryExecutor<>(operations, AccountEntity.class);
 *
 * List<AccountEntity> page = executor.findAll(FilterRequest.empty(), query);
 *
 * long total = executor.count(FilterRequest.empty());
 * }
 *
 * @param  <E> the mapped entity type rows are read into.
 * @author     Malcolm Rozé
 * @see        RelationalCriteriaFactory
 * @since      0.9.0
 */
public final class JdbcQueryExecutor<E> {

    /** The blocking Spring Data JDBC entry point. */
    private final JdbcAggregateOperations operations;

    /** Supplies the mapping metadata used to read a row's keyset values. */
    private final Supplier<RelationalPersistentEntity<?>> mappedEntity;

    /** Resolves the ids a full-text search matches. */
    private final JdbcFullTextSearch fullTextSearch;

    /** The mapped entity class rows are read into. */
    private final Class<E> entityType;

    /** The criteria every row read must also satisfy, such as the soft-delete restriction; empty for none. */
    private final Criteria standing;

    /** The relationships a filter path may start at, resolved before the filter becomes a criteria. */
    private final RelationshipFilters relationships;

    /** The related rows and owners the relationships are resolved with. */
    private final RelationshipFilters.Lookups lookups;

    /**
     * Creates an executor bound to the aggregate operations and mapped
     * entity type.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations backing the
     *                            full-text search.
     * @param mappedEntity        supplies the mapping metadata used to read a
     *                            row's keyset values, resolved on first use so
     *                            construction cannot fail.
     * @param entityClass         the mapped entity class rows are read into.
     */
    public JdbcQueryExecutor(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Supplier<RelationalPersistentEntity<?>> mappedEntity, final Class<E> entityClass) {

        this(aggregateOperations, jdbcOperations, mappedEntity, entityClass, Criteria.empty());
    }

    /**
     * Creates an executor that confines every read to the rows satisfying a standing criteria.
     *
     * <p>
     * The standing criteria is conjoined to every statement the executor runs — page, count and the
     * criteria-taking variants alike — so no read path can return a row the restriction hides. The soft-delete
     * restriction {@link JdbcSoftDelete#visible()} is the intended use.
     * </p>
     *
     * {@snippet :
     *
     * JdbcQueryExecutor<NoteEntity> visibleOnly
     *     = new JdbcQueryExecutor<>(operations, jdbc, mappedEntity, NoteEntity.class, JdbcSoftDelete.visible());
     * }
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations backing the full-text search.
     * @param mappedEntity        supplies the mapping metadata used to read a row's keyset values.
     * @param entityClass         the mapped entity class rows are read into.
     * @param standingFilter      the criteria every row read must also satisfy.
     */
    public JdbcQueryExecutor(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Supplier<RelationalPersistentEntity<?>> mappedEntity, final Class<E> entityClass,
        final Criteria standingFilter) {

        this(aggregateOperations, jdbcOperations, mappedEntity, entityClass, standingFilter,
            RelationshipFilters.builder().build(), RelationshipFilters.Lookups.NONE);
    }

    /**
     * Creates an executor that also answers a filter reaching through a relationship ({@code company.name}).
     *
     * <p>
     * The related rows are looked up first through {@code related} — which asks the related entity's own output
     * port, so its tenant, owner and soft-delete restriction apply — and the criterion becomes one on this table's
     * own foreign key or identifier, see {@link RelationshipFilters}. The page, the cursor, the counts and the
     * criteria-taking variants all resolve through it.
     * </p>
     *
     * {@snippet :
     *
     * JdbcQueryExecutor<TrackEntity> tracks = new JdbcQueryExecutor<>(operations, jdbc, mapped, TrackEntity.class,
     *     Criteria.empty(), RelationshipFilters.builder().toOne("album").build(),
     *     JdbcRelationshipLookups.of(jdbc, Map.of("album", albums)));
     * }
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations backing the full-text search.
     * @param mappedEntity        supplies the mapping metadata used to read a row's keyset values.
     * @param entityClass         the mapped entity class rows are read into.
     * @param standingFilter      the criteria every row read must also satisfy.
     * @param registered          the relationships a filter path may start at.
     * @param related             the related rows and owners they are resolved with.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The JdbcAggregateOperations is a Spring-managed singleton; storing the shared reference is "
            + "the intended wiring, not a representation exposure.")
    public JdbcQueryExecutor(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Supplier<RelationalPersistentEntity<?>> mappedEntity, final Class<E> entityClass,
        final Criteria standingFilter, final RelationshipFilters registered,
        final RelationshipFilters.Lookups related) {

        this.operations = aggregateOperations;
        this.mappedEntity = mappedEntity;
        this.entityType = entityClass;
        this.fullTextSearch = new JdbcFullTextSearch(jdbcOperations, mappedEntity);
        this.standing = standingFilter;
        this.relationships = registered;
        this.lookups = related;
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

        return count(filter, Criteria.empty());
    }

    /**
     * Counts the rows matching the filter within a restriction the caller
     * imposes, such as the rows an owned entity's subject may reach.
     *
     * <p>
     * The restriction is joined to the whole filter as a conjunct, never
     * appended to its criteria: a filter combined with {@code OR} would
     * otherwise let every row matching its first term escape the
     * restriction.
     * </p>
     *
     * {@snippet :
     *
     * long mine = executor.count(filter, Criteria.where("owner").is("alice"));
     * }
     *
     * @param  filter      the framework filter request.
     * @param  restriction the criteria every counted row must also satisfy;
     *                     {@link Criteria#empty()} for none.
     * @return             the matching row count.
     */
    public long count(final FilterRequest filter, final Criteria restriction) {

        return count(restricted(filter, restriction, false).criteria());
    }

    private long count(final Criteria criteria) {

        return operations.count(Query.query(criteria), entityType);
    }

    /**
     * Counts the rows matching a criteria the caller composed, used by the
     * generated link surface to count across a join table.
     *
     * @param  criteria the criteria to match.
     * @return          the matching row count.
     */
    public long countMatching(final Criteria criteria) {

        return count(RelationalConjunction.conjoin(criteria, standing));
    }

    /**
     * Finds the rows matching a criteria the caller composed, for the given
     * page query.
     *
     * <p>
     * The generated many-to-many link surface uses this to read the related
     * side: it supplies the subquery predicate correlating the join table,
     * and the ordinary sort and pagination apply on top of it unchanged.
     * </p>
     *
     * @param  criteria the criteria to match.
     * @param  query    the page query (request, order, fetch plan).
     * @return          the matching page, in the query's declared order.
     */
    public Page<E> findAllMatching(final Criteria criteria, final FindAllQuery<E> query) {

        final PageRequest request = query.request();
        final Criteria confined = RelationalConjunction.conjoin(criteria, standing);

        if (request instanceof final CursorPageRequest cursorRequest) {

            return cursorPage(confined, cursorRequest, query.order());
        }
        return offsetPage(confined, (OffsetPageRequest) request, query.order());
    }

    /**
     * Finds every row of the table for the given page query, with no filter
     * applied.
     *
     * @param  query the page query (request, order, fetch plan).
     * @return       the matching page.
     */
    public Page<E> findAll(final FindAllQuery<E> query) {

        return findAll(FilterRequest.empty(), query);
    }

    /**
     * Finds the rows matching the filter for the given page query,
     * paginating by offset or by keyset cursor according to the request's
     * mode.
     *
     * @param  filter the framework filter request.
     * @param  query  the page query (request, order, fetch plan).
     * @return        the matching page, in the query's declared order.
     */
    public Page<E> findAll(final FilterRequest filter, final FindAllQuery<E> query) {

        return findAll(filter, Criteria.empty(), query);
    }

    /**
     * Finds the rows matching the filter within a restriction the caller
     * imposes, such as the rows an owned entity's subject may reach.
     *
     * <p>
     * The restriction is joined to the whole filter as a conjunct, and the
     * page total counts the same restricted rows the page shows — a total
     * over the unrestricted filter would disclose how many rows the caller
     * cannot see.
     * </p>
     *
     * {@snippet :
     *
     * Page<NoteEntity> mine = executor.findAll(filter, Criteria.where("owner").is("alice"), query);
     * }
     *
     * @param  filter      the framework filter request.
     * @param  restriction the criteria every returned row must also satisfy;
     *                     {@link Criteria#empty()} for none.
     * @param  query       the page query (request, order, fetch plan).
     * @return             the matching page, in the query's declared order.
     */
    public Page<E> findAll(final FilterRequest filter, final Criteria restriction, final FindAllQuery<E> query) {

        final String term = FullTextTerm.of(filter);
        final boolean byRelevance = term != null && FullTextSearch.ranksByRelevance(query.order());
        final Restricted restricted = restricted(filter, restriction, byRelevance);
        final PageRequest request = query.request();

        if (request instanceof final CursorPageRequest cursorRequest) {

            return cursorPage(restricted.criteria(), cursorRequest, query.order());
        }
        final Page<E> page = offsetPage(restricted.criteria(), (OffsetPageRequest) request, query.order());

        if (byRelevance) {

            return reorderByRelevance(page, restricted.ranked(), (OffsetPageRequest) request);
        }
        return page;
    }

    private Restricted restricted(final FilterRequest asked, final Criteria restriction, final boolean byRelevance) {

        final FilterRequest filter = relationships.resolve(asked, lookups);
        final String term = FullTextTerm.of(filter);
        final List<Object> ranked = matchedIds(term, byRelevance);
        final Criteria requested = FullTextSearch
            .restrictToMatches(RelationalCriteriaFactory.toCriteriaWithoutFullText(filter), term, ranked);
        return new Restricted(
            RelationalConjunction.conjoin(RelationalConjunction.conjoin(requested, restriction), standing), ranked);
    }

    private Page<E> reorderByRelevance(final Page<E> page, final List<Object> ranked, final OffsetPageRequest request) {

        final List<E> ordered = FullTextSearch.orderByRelevance(page.content(), ranked, mappedEntity.get());

        if (page.hasTotals()) {

            return OffsetPage.of(ordered, request, page.totalElements());
        }
        return OffsetPage.of(ordered, request);
    }

    private List<Object> matchedIds(final @Nullable String term, final boolean byRelevance) {

        if (term == null) {

            return List.of();
        }
        return fullTextSearch.matchingIds(term, byRelevance);
    }

    private Page<E> offsetPage(final Criteria criteria, final OffsetPageRequest request, final Order<E> order) {

        final Query selectQuery = Query.query(criteria)
            .sort(RelationalSortFactory.sort(order))
            .limit(request.size())
            .offset(request.offset());
        final List<E> content = readAll(selectQuery);

        if (request.requestTotal()) {

            return OffsetPage.of(content, request, count(criteria));
        }
        return OffsetPage.of(content, request);
    }

    private Page<E> cursorPage(final Criteria criteria, final CursorPageRequest request, final Order<E> order) {

        final Traversal traversal = RelationalSortFactory.traversalOf(request);
        final Criteria positioned = request.cursor()
            .map(cursor -> RelationalConjunction.conjoin(criteria,
                RelationalKeysetCriteriaFactory.toCriteria(cursor, RelationalSortFactory.ascendingFlags(order),
                    traversal)))
            .orElse(criteria);

        // Paging backwards must walk away from the cursor, so the database sorts in the reverse
        // direction to bring the adjacent rows into the LIMIT window; the page is then flipped back
        // so the caller always receives rows in the query's declared order.
        final Query selectQuery
            = Query.query(positioned).sort(RelationalSortFactory.sortFor(traversal, order)).limit(request.size());
        final List<E> read = readAll(selectQuery);
        final List<E> content;

        if (traversal == Traversal.AFTER) {

            content = read;
        } else {

            content = RelationalSortFactory.reversed(read);
        }
        final List<PageRequest.Cursor> cursors = new JdbcCursorTokens<E>(mappedEntity.get()).forRows(content, order);

        if (request.requestTotal()) {

            return CursorPage.of(content, cursors, request, count(criteria));
        }
        return CursorPage.of(content, cursors, request);
    }

    private List<E> readAll(final Query selectQuery) {

        return operations.findAll(selectQuery, entityType).stream().toList();
    }

    /**
     * The criteria a read runs with, and the ids a relevance-ranked search
     * matched in rank order.
     *
     * @param criteria the composed criteria.
     * @param ranked   the matched ids, empty when the read carries no
     *                 relevance-ranked search.
     */
    private record Restricted(Criteria criteria, List<Object> ranked) {

        Restricted {

            ranked = List.copyOf(ranked);
        }
    }
}
