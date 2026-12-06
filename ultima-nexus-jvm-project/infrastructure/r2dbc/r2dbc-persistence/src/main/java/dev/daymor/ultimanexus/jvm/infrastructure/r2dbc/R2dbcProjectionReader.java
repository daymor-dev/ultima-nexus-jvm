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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.query.Criteria;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Sort;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Reads a named projection of a reactive entity: the row, or a page of rows, as the projection record, selecting
 * only the columns that record takes.
 *
 * <p>
 * The caller composes the whole criteria, owner scope included (the generated repository builds it with
 * {@link R2dbcOwnershipResolver}); this reader conjoins the entity's standing filter (the soft-delete visibility)
 * and never widens it. Because the rows are read as the projection record, a column outside the projection is not
 * selected, so it cannot reach the response.
 * </p>
 *
 * <p>
 * A cursor page carries, per row, the sort keys and the id of that row. They are read from the projection record,
 * so a cursor request against a projection that does not carry every sort key and the {@code id} is refused with
 * an {@link InvalidInputException} rather than answered with cursors that skip or repeat rows.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcProjectionReader<TrackEntity, TrackSummary> reader
 *     = new R2dbcProjectionReader<>(template, TrackEntity.class, TrackSummary.class, Criteria.empty());
 *
 * Mono<TrackSummary> one = reader.findOne(Criteria.where("id").is(id).and(scope));
 *
 * Mono<Page<TrackSummary>> page = reader.findPage(scope, query);
 * }
 *
 * @param  <E> the entity type the projection views.
 * @param  <P> the projection record type.
 * @author     Malcolm Rozé
 * @see        R2dbcQueryExecutor
 * @since      0.9.0
 */
public final class R2dbcProjectionReader<E, P> {

    /** The id property, the last component of every cursor. */
    private static final String ID_PROPERTY = "id";

    /** The argument name of the criteria. */
    private static final String CRITERIA_ARG = "criteria";

    /** The executor reading entity rows as {@code P}. */
    private final R2dbcQueryExecutor<E> executor;

    /** The projection record class. */
    private final Class<P> projectionType;

    /**
     * Creates a reader for one projection.
     *
     * @param entityTemplate  the template the reads run through.
     * @param entityClass     the mapped entity class the projection views.
     * @param projectionClass the projection record class; every component must name a mapped property.
     * @param standingFilter  the criteria every read is confined to (for example the rows not soft-deleted).
     */
    public R2dbcProjectionReader(
        final R2dbcEntityOperations entityTemplate, final Class<E> entityClass, final Class<P> projectionClass,
        final Criteria standingFilter) {

        Objects.requireNonNull(projectionClass, "projectionClass");
        this.executor = new R2dbcQueryExecutor<>(entityTemplate, entityClass, standingFilter);
        this.projectionType = projectionClass;
    }

    /**
     * Reads the one row matching the criteria as the projection.
     *
     * @param  criteria the criteria to match, owner scope included.
     * @return          the projection, or empty when no row matches.
     */
    public Mono<P> findOne(final Criteria criteria) {

        Objects.requireNonNull(criteria, CRITERIA_ARG);
        return executor.findOneMatching(criteria, projectionType);
    }

    /**
     * Reads one page of the rows matching the criteria as the projection.
     *
     * @param  criteria the criteria to match, owner scope included.
     * @param  query    the page query.
     * @return          the page; it carries a total only when the request asked for one.
     */
    public Mono<Page<P>> findPage(final Criteria criteria, final FindAllQuery<E> query) {

        Objects.requireNonNull(criteria, CRITERIA_ARG);
        Objects.requireNonNull(query, "query");
        final PageRequest request = query.request();
        final Mono<Long> total;

        if (request.requestTotal()) {

            total = executor.countMatching(criteria);
        } else {

            total = Mono.empty();
        }
        return executor.findAllMatching(criteria, query, projectionType)
            .collectList()
            .flatMap(rows -> total.map(count -> assemble(rows, query, count))
                .switchIfEmpty(Mono.fromSupplier(() -> assemble(rows, query, null))));
    }

    private Page<P> assemble(final List<P> rows, final FindAllQuery<E> query, final @Nullable Long totalOrNull) {

        final PageRequest request = query.request();

        if (request instanceof final CursorPageRequest cursorRequest) {

            return new CursorPage<>(rows, cursorsFor(rows, query), cursorRequest, totalOrNull);
        }
        return new OffsetPage<>(rows, request, totalOrNull);
    }

    private List<PageRequest.Cursor> cursorsFor(final List<P> rows, final FindAllQuery<E> query) {

        final List<String> properties = new ArrayList<>();

        for (final Sort<? super E> sort: query.order()) {

            if (!ID_PROPERTY.equals(sort.property())) {

                properties.add(sort.property());
            }
        }
        properties.add(ID_PROPERTY);
        final List<RecordComponent> components = new ArrayList<>(properties.size());

        for (final String property: properties) {

            components.add(componentNamed(property));
        }
        final List<PageRequest.Cursor> cursors = new ArrayList<>(rows.size());

        for (final P row: rows) {

            cursors.add(cursorOf(row, properties, components));
        }
        return cursors;
    }

    private RecordComponent componentNamed(final String property) {

        for (final RecordComponent component: projectionType.getRecordComponents()) {

            if (component.getName().equals(property)) {

                return component;
            }
        }
        throw new InvalidInputException("Cursor paging on "
            + projectionType.getSimpleName()
            + " needs the property '"
            + property
            + "' in the projection, because a cursor carries the sort keys and the id of its row.");
    }

    private PageRequest.Cursor cursorOf(
        final P row, final List<String> properties, final List<RecordComponent> components) {

        final Map<String, Object> keyset = new LinkedHashMap<>();

        for (int index = 0; index < properties.size(); index++) {

            keyset.put(properties.get(index), valueOf(row, components.get(index)));
        }
        return PageRequest.Cursor.forKeyset(keyset);
    }

    private static Object valueOf(final Object row, final RecordComponent component) {

        try {

            return component.getAccessor().invoke(row);
        } catch (final IllegalAccessException | InvocationTargetException ex) {

            throw new IllegalStateException("Cannot read '" + component.getName() + "' from " + row, ex);
        }
    }
}
