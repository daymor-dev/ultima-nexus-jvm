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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.io.Serializable;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment implementing the predicate-driven
 * full-replacement bulk-update output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #updateAllFiltered(Identifiable, FilterRequest, BulkLimits)}.
 * The fragment loads every row matching the filter via JPA Criteria
 * (ordered by the bound column and capped to {@code N} when the
 * request is bounded — {@code ?limit=N&order=col}), then for each
 * match rebuilds the replacement value carrying the matched row's
 * identity (and optimistic-lock version) and {@code merge}s it back
 * into the persistence context, then flushes the unit of work —
 * letting JPA dirty checking issue the {@code UPDATE} statements
 * (batched when JDBC batching is enabled), auto-increment the
 * {@code @Version} column when present, and run any
 * {@code @PreUpdate} / {@code @PostUpdate} callbacks. Routing
 * through the persistence context keeps the operation correct in the
 * presence of cascading children and lifecycle callbacks; a
 * single-statement {@code CriteriaUpdate} optimisation is not
 * implemented.
 * </p>
 *
 * <p>
 * By default the merged value is a full replacement —
 * {@link #rebuildWithIdentity(Identifiable, Identifiable)} carries
 * over only the row's identity and version, so every other column
 * takes the template's value (which may be {@code NULL}). When the
 * request carries {@code Prefer: missing=default}, the fragment
 * instead calls {@link #mergeKeepingMissing(Identifiable, Identifiable)},
 * which keeps the target row's current value for every attribute
 * that is {@code null} in the template — "set what I sent, leave the
 * rest alone".
 * </p>
 *
 * <p>
 * Neither {@link #rebuildWithIdentity(Identifiable, Identifiable)}
 * nor {@link #mergeKeepingMissing(Identifiable, Identifiable)} has a
 * meaningful default — generated entities are built through a Lombok
 * {@code toBuilder()} chain rather than mutated through setters, and
 * the {@code @Version} accessor is entity-specific — so generated
 * repositories override both with the entity's {@code toBuilder()}
 * chain. Until the generated overrides exist, calling the fragment
 * raises an {@link UnsupportedOperationException}.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryUpdateFiltered<UUID, CompanyEntity> {
 *
 *     @Override
 *     default Class<CompanyEntity> entityClass() {
 *
 *         return CompanyEntity.class;
 *     }
 *
 *     @Override
 *     default CompanyEntity rebuildWithIdentity(CompanyEntity template, CompanyEntity row) {
 *
 *         return template.toBuilder().id(row.getId()).version(row.getVersion()).build();
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateFiltered
 * @see        FilteredWriteRowLoader
 * @see        FilteredWriteExecutorHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryUpdateFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, OutputPortUpdateFiltered<I, E> {

    /**
     * Returns the entity class the update targets. Generated
     * repositories override this to return the
     * {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    /**
     * Rebuilds the replacement {@code template} carrying the matched
     * {@code row}'s identity (and optimistic-lock version, when the
     * entity has one), producing a detached instance the fragment
     * {@code merge}s back into the persistence context — a full
     * replacement: every column other than identity/version takes
     * the template's value. Generated repositories override this
     * with the entity's {@code toBuilder()} chain; the default
     * raises an {@link UnsupportedOperationException}.
     *
     * @param  template the replacement template.
     * @param  row      the matched managed row whose identity (and
     *                  version) the rebuilt instance must carry.
     * @return          a detached entity equal in state to
     *                  {@code template} but bearing {@code row}'s
     *                  identity and version.
     */
    default E rebuildWithIdentity(final E template, final E row) {

        throw new UnsupportedOperationException("Predicate-driven full-replacement update for "
            + entityClass().getSimpleName()
            + " requires the generated rebuildWithIdentity(...) override");
    }

    /**
     * Rebuilds the matched {@code row} keeping its current value for
     * every attribute that is {@code null} in {@code template} —
     * the {@code Prefer: missing=default} semantic ("set what I
     * sent, leave the rest alone"). Generated repositories override
     * this with a per-attribute {@code toBuilder()} chain; the
     * default raises an {@link UnsupportedOperationException}.
     *
     * @param  template the replacement template; {@code null}
     *                  attributes keep the row's current value.
     * @param  row      the matched managed row.
     * @return          a detached entity carrying {@code row}'s
     *                  identity (and version) and, per attribute,
     *                  the template's value when non-{@code null}
     *                  else the row's.
     */
    default E mergeKeepingMissing(final E template, final E row) {

        throw new UnsupportedOperationException("Predicate-driven partial update (Prefer: missing=default) for "
            + entityClass().getSimpleName()
            + " requires the generated mergeKeepingMissing(...) override");
    }

    @Override
    default BulkResult<E> updateAllFiltered(final E template, final FilterRequest filter, final BulkLimits limits) {

        return replaceMatching(template, filter, limits, null);
    }

    /**
     * Replaces every matching row that {@code writableRows} also admits.
     *
     * <p>
     * The peer a persistence adapter calls for an entity whose rows belong to a
     * subject: the narrowing joins the whole query as a conjunct, so no criterion
     * of the caller's filter — combined with {@code OR} or not — reaches a row
     * the caller may not change.
     * </p>
     *
     * {@snippet :
     *
     * BulkResult<NoteEntity> result = repository.updateAllFiltered(template, filter, limits, ownership.writable());
     * }
     *
     * @param  template     the replacement template.
     * @param  filter       the predicate selecting the rows to replace.
     * @param  limits       the bulk limits, including the optional row bound.
     * @param  writableRows the rows the caller may change at all.
     * @return              a filtered result carrying the affected-row count.
     */
    default BulkResult<E> updateAllFiltered(
        final E template, final FilterRequest filter, final BulkLimits limits, final Specification<E> writableRows) {

        return replaceMatching(template, filter, limits, writableRows);
    }

    private BulkResult<E> replaceMatching(
        final E template, final FilterRequest filter, final BulkLimits limits,
        final @Nullable Specification<E> writableRows) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        return FilteredWriteExecutorHolder.execute(entityManager -> {

            final List<E> rows
                = FilteredWriteRowLoader.loadWithin(entityManager, entityClass(), filter, bounds, writableRows);

            for (final E row: rows) {

                entityManager.merge(rebuiltReplacement(template, row, bounds.missingAsDefault()));
            }
            entityManager.flush();
            return BulkResult.filtered(rows.size());
        });
    }

    private E rebuiltReplacement(final E template, final E row, final boolean keepMissing) {

        if (keepMissing) {

            return mergeKeepingMissing(template, row);
        }
        return rebuildWithIdentity(template, row);
    }
}
