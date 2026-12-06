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

import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetCriteriaFactory.Traversal;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalKeysetValueCoercer;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalSortFactory;

/**
 * Cuts one page of an entity's table, by offset or by keyset cursor, reading each row as the entity or as a
 * projection of it.
 *
 * <p>
 * The one place the page query is built, so the entity read ({@link R2dbcQueryExecutor}) and the projection read
 * ({@link R2dbcProjectionReader}) page identically.
 * </p>
 *
 * {@snippet :
 *
 * Flux<TrackSummary> rows = pages.byOffset(criteria, offset, order, TrackSummary.class);
 * }
 *
 * @param  <E> the entity type whose table is paged.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
final class R2dbcRowPages<E> {

    /** The template the page queries run through. */
    private final R2dbcEntityOperations template;

    /** The mapped entity class. */
    private final Class<E> entityType;

    /**
     * Creates the page cutter of one entity.
     *
     * @param entityTemplate the template the queries run through.
     * @param entityClass    the mapped entity class whose table is paged.
     */
    R2dbcRowPages(final R2dbcEntityOperations entityTemplate, final Class<E> entityClass) {

        this.template = entityTemplate;
        this.entityType = entityClass;
    }

    <R> Flux<R> byOffset(
        final Criteria criteria, final OffsetPageRequest offset, final Order<E> order, final Class<R> resultType) {

        final Query selectQuery = Query.query(criteria)
            .sort(RelationalSortFactory.sort(order))
            .limit(offset.size())
            .offset(offset.offset());
        return template.select(entityType).as(resultType).matching(selectQuery).all();
    }

    <R> Flux<R> byCursor(
        final Criteria criteria, final CursorPageRequest request, final Order<E> order, final Class<R> resultType) {

        final Traversal traversal = RelationalSortFactory.traversalOf(request);
        final Criteria positioned = request.cursor()
            .map(cursor -> RelationalConjunction.conjoin(criteria,
                RelationalKeysetCriteriaFactory.toCriteria(coerceKeyset(cursor),
                    RelationalSortFactory.ascendingFlags(order), traversal)))
            .orElse(criteria);

        // Paging backwards must walk away from the cursor, so the database sorts in the reverse
        // direction to bring the adjacent rows into the LIMIT window; the page is then flipped back
        // so the caller always receives rows in the query's declared order.
        final Query selectQuery
            = Query.query(positioned).sort(RelationalSortFactory.sortFor(traversal, order)).limit(request.size());
        final Flux<R> rows = template.select(entityType).as(resultType).matching(selectQuery).all();

        if (traversal == Traversal.AFTER) {

            return rows;
        }
        return rows.collectList().flatMapIterable(RelationalSortFactory::reversed);
    }

    // A cursor token round-trips its keyset values through JSON, so a UUID id comes back as a String and
    // the keyset predicate would compare it as text — an order the uuid-typed ORDER BY does not share,
    // which drops or repeats rows on a cursor walk. Retyping each value to its mapped property type first
    // makes the predicate bind a UUID against a uuid column and compare in the same order the query sorts.
    private PageRequest.Cursor coerceKeyset(final PageRequest.Cursor cursor) {

        return new RelationalKeysetValueCoercer(
            template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType),
            template.getConverter().getConversionService()).coerce(cursor);
    }
}
