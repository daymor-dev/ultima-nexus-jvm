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

import java.util.List;
import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.FullTextSearch;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.FullTextTerm;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalCriteriaFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalSortFactory;

/**
 * Executes the framework's filtered find and count queries reactively
 * against a Spring Data R2DBC table, emitting an element stream and a
 * separate total so a generated reactive R2DBC output adapter stays thin.
 *
 * <p>
 * This is the reactive counterpart to the blocking
 * {@code JooqQueryExecutor}: the adapter holds one of these per entity and
 * delegates its reactive {@code findAll} and {@code count} to it, supplying
 * only the {@link R2dbcEntityOperations} and the mapped entity class. The
 * executor translates the {@link FilterRequest} to a Spring Data
 * {@link Criteria} through {@link RelationalCriteriaFactory}, applies the
 * {@link Order} as a Spring Data {@code Sort}, paginates by offset, and returns a
 * {@link Flux} of the mapped rows — never a materialised page. The total
 * element count is a separate {@link Mono}; assembling the two into
 * pagination metadata is the application layer's job, so no page is
 * realised on the event loop.
 * </p>
 *
 * <p>
 * Both pagination modes the framework's neutral {@link PageRequest} models are
 * supported. An {@link OffsetPageRequest} carries the page size and offset,
 * which map directly onto the {@link Query}'s {@code LIMIT} / {@code OFFSET}.
 * A {@link CursorPageRequest} is translated by
 * {@link RelationalKeysetCriteriaFactory} into the lexicographic keyset predicate
 * that seeks straight to the boundary row — stable under concurrent writes,
 * and free of the deep-page cost {@code OFFSET} pays.
 * </p>
 *
 * <p>
 * A full-text ({@code MATCHES}) criterion is resolved like the blocking JDBC
 * backend does, through the shared {@link FullTextSearch}: one statement over
 * the generated {@code search_vector} column selects the matching ids, which
 * are folded back into the query as an {@code IN} so every other criterion,
 * the sort and the pagination stay on the mapped path. Asked for
 * {@code _searchRank} order, an offset page is ranked across the whole match
 * before it is sliced.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcQueryExecutor<AccountEntity> executor = new R2dbcQueryExecutor<>(template, AccountEntity.class);
 *
 * Flux<AccountEntity> page = executor.findAll(FilterRequest.empty(), query);
 *
 * Mono<Long> total = executor.count(FilterRequest.empty());
 * }
 *
 * @param  <E> the mapped entity type rows are read into.
 * @author     Malcolm Rozé
 * @see        RelationalCriteriaFactory
 * @since      0.9.0
 */
public final class R2dbcQueryExecutor<E> {

    /** The reactive Spring Data entry point. */
    private final R2dbcEntityOperations template;

    /** The mapped entity class rows are read into. */
    private final Class<E> entityType;

    /** The criteria every row read must also satisfy, such as the soft-delete restriction; empty for none. */
    private final Criteria standing;

    /** Cuts the pages of the entity's table. */
    private final R2dbcRowPages<E> pages;

    /** The relationships a filter path may start at, resolved before the filter becomes a criteria. */
    private final R2dbcRelationships relationships;

    /**
     * Creates an executor bound to a template and mapped entity type.
     *
     * @param entityTemplate the reactive Spring Data entry point.
     * @param entityClass    the mapped entity class rows are read into.
     */
    public R2dbcQueryExecutor(final R2dbcEntityOperations entityTemplate, final Class<E> entityClass) {

        this(entityTemplate, entityClass, Criteria.empty());
    }

    /**
     * Creates an executor that confines every read to the rows satisfying a standing criteria.
     *
     * <p>
     * The standing criteria is conjoined to every statement the executor runs — page, count and the
     * criteria-taking variants alike — so no read path can return a row the restriction hides. The soft-delete
     * restriction {@link R2dbcSoftDelete#visible()} is the intended use.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcQueryExecutor<NoteEntity> visibleOnly
     *     = new R2dbcQueryExecutor<>(template, NoteEntity.class, R2dbcSoftDelete.visible());
     * }
     *
     * @param entityTemplate the reactive Spring Data entry point.
     * @param entityClass    the mapped entity class rows are read into.
     * @param standingFilter the criteria every row read must also satisfy.
     */
    public R2dbcQueryExecutor(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Criteria standingFilter) {

        this(entityTemplate, entityClass, standingFilter, R2dbcRelationships.none());
    }

    /**
     * Creates an executor that also answers a filter reaching through a relationship ({@code company.name}).
     *
     * <p>
     * The related rows are looked up first through the related entity's own reactive output port, so its tenant,
     * owner and soft-delete restriction apply, and the criterion becomes one on this table's own foreign key or
     * identifier, see {@link R2dbcRelationships}. The page, the cursor and the counts all resolve through it.
     * </p>
     *
     * {@snippet :
     *
     * R2dbcQueryExecutor<TrackEntity> tracks = new R2dbcQueryExecutor<>(template, TrackEntity.class, Criteria.empty(),
     *     R2dbcRelationships.of(RelationshipFilters.builder().toOne("album").build(), Map.of("album", albums)));
     * }
     *
     * @param entityTemplate the reactive entity template rows are read through.
     * @param entityClass    the mapped entity class rows are read into.
     * @param standingFilter the criteria every row read must also satisfy.
     * @param related        the relationships a filter path may start at and their related rows.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The R2dbcEntityOperations is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public R2dbcQueryExecutor(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Criteria standingFilter,
        final R2dbcRelationships related) {

        R2dbcTenancy.requireConfined(entityTemplate, entityClass);
        this.template = entityTemplate;
        this.entityType = entityClass;
        this.standing = standingFilter;
        this.pages = new R2dbcRowPages<>(entityTemplate, entityClass);
        this.relationships = related;
    }

    /**
     * Counts every row of the table reactively.
     *
     * @return a publisher emitting the single total count.
     */
    public Mono<Long> count() {

        return count(FilterRequest.empty());
    }

    /**
     * Counts the rows matching the filter reactively.
     *
     * @param  filter the framework filter request.
     * @return        a publisher emitting the single matching count.
     */
    public Mono<Long> count(final FilterRequest filter) {

        return resolve(filter, false)
            .flatMap(resolved -> template.select(entityType).matching(Query.query(resolved.criteria())).count());
    }

    /**
     * Finds every row of the table for the given page query reactively,
     * with no filter applied.
     *
     * @param  query the page query (request, order, fetch plan).
     * @return       a publisher streaming the matching rows.
     */
    public Flux<E> findAll(final FindAllQuery<E> query) {

        return findAll(FilterRequest.empty(), query);
    }

    /**
     * Finds the rows matching the filter for the given page query
     * reactively, paginating by offset or by keyset cursor according to the
     * request's mode.
     *
     * @param  filter the framework filter request.
     * @param  query  the page query (request, order, fetch plan).
     * @return        a publisher streaming the matching rows.
     */
    public Flux<E> findAll(final FilterRequest filter, final FindAllQuery<E> query) {

        final boolean byRelevance = FullTextSearch.ranksByRelevance(query.order());
        return resolve(filter, byRelevance).flatMapMany(resolved -> page(resolved, query, byRelevance));
    }

    /**
     * Counts the rows matching a criteria the caller composed, used by the
     * generated link surface to count across a join table.
     *
     * @param  criteria the criteria to match.
     * @return          a publisher emitting the matching row count.
     */
    public Mono<Long> countMatching(final Criteria criteria) {

        return template.select(entityType)
            .matching(Query.query(RelationalConjunction.conjoin(criteria, standing)))
            .count();
    }

    /**
     * Finds the rows matching a criteria the caller composed, for the given
     * page query.
     *
     * <p>
     * The generated many-to-many link surface uses this to read the related
     * side: it supplies the predicate correlating the join table, and the
     * ordinary sort and pagination apply on top of it unchanged.
     * </p>
     *
     * @param  criteria the criteria to match.
     * @param  query    the page query (request, order, fetch plan).
     * @return          a publisher streaming the matching rows.
     */
    public Flux<E> findAllMatching(final Criteria criteria, final FindAllQuery<E> query) {

        return findAllMatching(criteria, query, entityType);
    }

    /**
     * Finds the rows matching a criteria the caller composed, for the given
     * page query, reading each row as {@code resultType}.
     *
     * <p>
     * A projection record is read here instead of the entity: Spring Data
     * R2DBC then selects only the columns the record's constructor takes, so a
     * column outside the projection never leaves the database. The sort and
     * the keyset predicate still name the entity's own columns.
     * </p>
     *
     * {@snippet :
     *
     * Flux<TrackSummary> rows = executor.findAllMatching(Criteria.where("owner").is(owner), query, TrackSummary.class);
     * }
     *
     * @param  criteria   the criteria to match.
     * @param  query      the page query (request, order, fetch plan).
     * @param  resultType the class each row is read as.
     * @param  <R>        the row type.
     * @return            a publisher streaming the matching rows.
     */
    public <
        R> Flux<R> findAllMatching(final Criteria criteria, final FindAllQuery<E> query, final Class<R> resultType) {

        final PageRequest request = query.request();
        final Criteria confined = RelationalConjunction.conjoin(criteria, standing);

        if (request instanceof final CursorPageRequest cursorRequest) {

            return pages.byCursor(confined, cursorRequest, query.order(), resultType);
        }
        return pages.byOffset(confined, (OffsetPageRequest) request, query.order(), resultType);
    }

    /**
     * Finds the one row matching a criteria the caller composed, reading it as
     * {@code resultType}.
     *
     * {@snippet :
     *
     * Mono<TrackSummary> row = executor.findOneMatching(Criteria.where("id").is(id), TrackSummary.class);
     * }
     *
     * @param  criteria   the criteria to match.
     * @param  resultType the class the row is read as.
     * @param  <R>        the row type.
     * @return            a publisher emitting the row, or completing empty when none matches.
     */
    public <R> Mono<R> findOneMatching(final Criteria criteria, final Class<R> resultType) {

        return template.select(entityType)
            .as(resultType)
            .matching(Query.query(RelationalConjunction.conjoin(criteria, standing)))
            .one();
    }

    private Flux<E> page(final Resolved resolved, final FindAllQuery<E> query, final boolean byRelevance) {

        final PageRequest request = query.request();

        if (request instanceof final CursorPageRequest cursorRequest) {

            return pages.byCursor(resolved.criteria(), cursorRequest, query.order(), entityType);
        }
        final OffsetPageRequest offset = (OffsetPageRequest) request;

        if (byRelevance) {

            return findAllByRelevance(resolved, offset, query.order());
        }
        return pages.byOffset(resolved.criteria(), offset, query.order(), entityType);
    }

    // The ts_rank ordering cannot be a Query sort, so the page cannot be cut in SQL: ranking only the
    // rows of one window would reorder that window and leave the best match on a later page.
    private Flux<E> findAllByRelevance(final Resolved resolved, final OffsetPageRequest offset, final Order<E> order) {

        final Query selectQuery = Query.query(resolved.criteria()).sort(RelationalSortFactory.sort(order));
        return template.select(entityType)
            .matching(selectQuery)
            .all()
            .collectList()
            .flatMapIterable(rows -> FullTextSearch.orderByRelevance(rows, resolved.ranked(), mappedEntity()))
            .skip(offset.offset())
            .take(offset.size());
    }

    private Mono<Resolved> resolve(final FilterRequest asked, final boolean byRelevance) {

        return relationships.resolve(asked, template.getDatabaseClient())
            .flatMap(filter -> resolveResolved(filter, byRelevance));
    }

    private Mono<Resolved> resolveResolved(final FilterRequest filter, final boolean byRelevance) {

        final Criteria requested = RelationalCriteriaFactory.toCriteriaWithoutFullText(filter);
        final @Nullable String term = FullTextTerm.of(filter);

        if (term == null) {

            return Mono.just(new Resolved(RelationalConjunction.conjoin(requested, standing), List.of()));
        }
        return matchingIds(term, byRelevance).map(ids -> new Resolved(
            RelationalConjunction.conjoin(FullTextSearch.restrictToMatches(requested, term, ids), standing), ids));
    }

    private Mono<List<Object>> matchingIds(final String term, final boolean byRelevance) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final String sql;

        if (byRelevance) {

            sql = FullTextSearch.rankedMatchingIdsSql(mapped);
        } else {

            sql = FullTextSearch.matchingIdsSql(mapped);
        }
        return template.getDatabaseClient()
            .sql(sql)
            .bind(FullTextSearch.TERM_PARAM, term)
            .map((row, metadata) -> Objects.requireNonNull(row.get(0), "A matched row carries an id."))
            .all()
            .collectList();
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
    }

    private record Resolved(Criteria criteria, List<Object> ranked) {}
}
