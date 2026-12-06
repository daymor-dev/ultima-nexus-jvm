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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;

/**
 * Soft-deletes, restores and lists the trash of one Spring Data R2DBC table
 * through a mapped {@code deleted} flag column.
 *
 * <p>
 * Spring Data R2DBC offers no soft delete, so the framework maps the flag
 * itself: the generated entity declares a {@code boolean deleted} property that
 * is {@code @InsertOnlyProperty}, written {@code false} when the row is created
 * and never again by an entity write, so a stale replacement cannot silently
 * bring a deleted row back. This class is the only writer of the flag. Each
 * operation is one {@code UPDATE} (or one {@code SELECT}) whose
 * {@code WHERE} clause carries the flag's expected value, so the affected-row
 * count is the existence check and nothing can change the row between a check
 * and the write.
 * </p>
 *
 * <p>
 * Reads hide the trash by being handed {@link #visible()} as the standing
 * criteria of the {@link R2dbcQueryExecutor}; the adapter conjoins it to the
 * by-id lookups it issues itself.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcSoftDelete<NoteEntity> softDelete = new R2dbcSoftDelete<>(template, NoteEntity.class);
 *
 * Mono<Long> hidden = softDelete.markDeleted(Criteria.where("id").is(id));
 *
 * Mono<Long> back = softDelete.restore(Criteria.where("id").is(id));
 * }
 *
 * @param  <E> the mapped entity type whose rows are soft-deleted.
 * @author     Malcolm Rozé
 * @see        R2dbcQueryExecutor
 * @since      0.9.0
 */
public final class R2dbcSoftDelete<E> {

    /** The mapped property and column holding the flag. */
    public static final String DELETED = "deleted";

    /** The reactive Spring Data entry point. */
    private final R2dbcEntityOperations template;

    /** The mapped entity class. */
    private final Class<E> entityType;

    /**
     * Creates a helper bound to a template and mapped entity type.
     *
     * @param entityTemplate the reactive Spring Data entry point.
     * @param entityClass    the mapped entity class, which declares the {@value #DELETED} property.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The R2dbcEntityOperations is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public R2dbcSoftDelete(final R2dbcEntityOperations entityTemplate, final Class<E> entityClass) {

        R2dbcTenancy.requireConfined(entityTemplate, entityClass);
        this.template = entityTemplate;
        this.entityType = entityClass;
    }

    /**
     * The criteria every ordinary read of a soft-deletable table must satisfy.
     *
     * @return {@code deleted = false}.
     */
    public static Criteria visible() {

        return Criteria.where(DELETED).isFalse();
    }

    /**
     * Soft-deletes the visible rows matching the criteria.
     *
     * @param  rows which rows to delete, for example {@code Criteria.where("id").is(id)}.
     * @return      a publisher emitting how many rows were hidden; {@code 0} when none matched or all of them were
     *              deleted already.
     */
    public Mono<Long> markDeleted(final Criteria rows) {

        return template.update(entityType)
            .matching(Query.query(RelationalConjunction.conjoin(rows, visible())))
            .apply(Update.update(DELETED, true));
    }

    /**
     * Restores the soft-deleted rows matching the criteria.
     *
     * @param  rows which rows to restore, for example {@code Criteria.where("id").is(id)}.
     * @return      a publisher emitting how many rows became visible again; {@code 0} when none matched or none was
     *              deleted.
     */
    public Mono<Long> restore(final Criteria rows) {

        return template.update(entityType)
            .matching(Query.query(RelationalConjunction.conjoin(rows, hidden())))
            .apply(Update.update(DELETED, false));
    }

    /**
     * Streams the soft-deleted rows matching the criteria, in identifier order.
     *
     * @param  rows which rows to consider; {@link Criteria#empty()} for the whole trash.
     * @return      a publisher streaming the deleted rows.
     */
    public Flux<E> findDeleted(final Criteria rows) {

        final RelationalPersistentEntity<?> mapped
            = template.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
        final Sort byId = Sort.by(mapped.getRequiredIdProperty().getName());

        return template.select(entityType)
            .matching(Query.query(RelationalConjunction.conjoin(rows, hidden())).sort(byId))
            .all();
    }

    private static Criteria hidden() {

        return Criteria.where(DELETED).isTrue();
    }
}
