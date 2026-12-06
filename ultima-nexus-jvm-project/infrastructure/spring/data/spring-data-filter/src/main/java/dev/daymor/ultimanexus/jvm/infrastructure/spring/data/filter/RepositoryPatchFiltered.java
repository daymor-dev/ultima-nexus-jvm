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
import java.util.Optional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaUpdate;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.AssignmentKind;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.contract.patch.ScalarAssignment;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment implementing the predicate-driven
 * partial-update bulk-write output port.
 *
 * <p>
 * Extend this interface in your Spring Data repository to expose
 * {@link #patchAllFiltered(Patch, FilterRequest, BulkLimits)}. The
 * fragment asks the entity's {@link PatchApplier} to flatten the
 * document into a list of {@link ScalarAssignment}s via
 * {@link PatchApplier#asScalarAssignments(Patch)}:
 * </p>
 * <ul>
 * <li><strong>Flattenable</strong> (a pure scalar / embedded-scalar
 * / FK-by-id document) <em>and the request is not bounded</em> → a
 * single {@code UPDATE ... SET ... WHERE ...} statement via JPA
 * Criteria {@code CriteriaUpdate}, with the persistence context
 * cleared afterward. {@code FK_REFERENCE} assignments are not yet
 * wired in this fragment — a document carrying one falls through to
 * the load-and-apply path.</li>
 * <li><strong>Not flattenable</strong> (nested non-embedded
 * objects, collections, {@code move}/{@code copy}/{@code test}, or
 * any document the generated applier conservatively declines) — or
 * <strong>bounded</strong> ({@code ?limit=N&order=col}, which a
 * single {@code CriteriaUpdate} cannot express) → load every
 * matched row (ordered by the bound column and capped to {@code N}
 * when bounded), apply the document via
 * {@link PatchDispatcher#dispatch(Patch, Object, PatchApplier)},
 * and flush, so cascade and {@code @Pre*}/{@code @Post*} callbacks
 * run.</li>
 * </ul>
 *
 * <p>
 * The {@link PatchApplier#asScalarAssignments(Patch)} default
 * returns {@code Optional.empty()}, so until a generated
 * {@code {Entity}PatchApplier} overrides it every filtered patch
 * uses the safe load-and-apply path.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryPatchFiltered<UUID, CompanyEntity> {
 *
 *     @Override
 *     default Class<CompanyEntity> entityClass() {
 *
 *         return CompanyEntity.class;
 *     }
 *
 *     @Override
 *     default PatchApplier<CompanyEntity> patchApplier() {
 *
 *         return companyPatchApplier;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        OutputPortPatchFiltered
 * @see        PatchApplier
 * @see        ScalarAssignment
 * @see        FilteredWriteExecutorHolder
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryPatchFiltered<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I>, OutputPortPatchFiltered<I, E> {

    /**
     * Returns the entity class the patch targets. Generated
     * repositories override this to return the
     * {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    /**
     * Returns the entity-bound {@link PatchApplier} used both to
     * flatten the document into {@link ScalarAssignment}s and to
     * apply it row-by-row on the fallback path.
     *
     * <p>
     * A repository whose entity type coincides with its domain type
     * overrides this to return the generated
     * {@code {Entity}PatchApplier} directly. A repository that
     * bridges a separate domain model leaves it unimplemented and
     * instead drives
     * {@link #patchAllFiltered(Patch, FilterRequest, BulkLimits, PatchApplier)}
     * with an entity-adapting applier supplied at the layer
     * boundary; calling this default in that arrangement is a
     * wiring error.
     * </p>
     *
     * @return the patch applier; never {@code null}.
     */
    default PatchApplier<E> patchApplier() {

        throw new UnsupportedOperationException("Predicate-driven partial update for "
            + entityClass().getSimpleName()
            + " requires either a patchApplier() override or the explicit-applier patchAllFiltered overload");
    }

    @Override
    default BulkResult<E> patchAllFiltered(final Patch patch, final FilterRequest filter, final BulkLimits limits) {

        return patchAllFiltered(patch, filter, limits, patchApplier());
    }

    /**
     * Applies the patch to every matching row using an explicitly
     * supplied {@link PatchApplier}, so a bridging repository can
     * pass an entity-adapting applier built at the layer boundary.
     *
     * @param  patch   the patch document to apply.
     * @param  filter  the predicate selecting the rows to patch.
     * @param  limits  the bulk limits, including the optional
     *                 {@code ?limit=N&order=col} bound.
     * @param  applier the entity-bound applier driving both the
     *                 scalar-flattening and per-row paths.
     * @return         a filtered result carrying the affected-row
     *                 count.
     */
    default BulkResult<E> patchAllFiltered(
        final Patch patch, final FilterRequest filter, final BulkLimits limits, final PatchApplier<E> applier) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        final Optional<List<ScalarAssignment>> assignments = applier.asScalarAssignments(patch);
        return FilteredWriteExecutorHolder.execute(entityManager -> {

            if (!bounds.isBounded() && assignments.isPresent() && isAllScalarOrEmbedded(assignments.get())) {

                return patchBySingleStatement(entityManager, assignments.get(), filter);
            }
            return patchByLoadAndApply(entityManager, patch, filter, bounds, applier, null);
        });
    }

    /**
     * Applies the patch to every matching row that {@code writableRows} also
     * admits.
     *
     * <p>
     * The peer a persistence adapter calls for an entity whose rows belong to a
     * subject. The rows are always loaded and patched one by one, never rewritten
     * by a single {@code UPDATE}: a document may change the owner itself, and only
     * a row the applier sees can have its new owner decided before it is stored.
     * The narrowing joins the whole query as a conjunct, so no criterion of the
     * caller's filter reaches a row the caller may not change.
     * </p>
     *
     * {@snippet :
     *
     * BulkResult<NoteEntity> result
     *     = repository.patchAllFiltered(patch, filter, limits, claimingApplier, ownership.writable());
     * }
     *
     * @param  patch        the patch document to apply.
     * @param  filter       the predicate selecting the rows to patch.
     * @param  limits       the bulk limits, including the optional row bound.
     * @param  applier      the entity-bound applier, which decides each patched
     *                      row's owner.
     * @param  writableRows the rows the caller may change at all.
     * @return              a filtered result carrying the affected-row count.
     */
    default BulkResult<E> patchAllFiltered(
        final Patch patch, final FilterRequest filter, final BulkLimits limits, final PatchApplier<E> applier,
        final Specification<E> writableRows) {

        final FilteredWriteBounds bounds = limits.filteredWriteBounds();
        return FilteredWriteExecutorHolder
            .execute(entityManager -> patchByLoadAndApply(entityManager, patch, filter, bounds, applier, writableRows));
    }

    private static boolean isAllScalarOrEmbedded(final List<ScalarAssignment> assignments) {

        for (final ScalarAssignment assignment: assignments) {

            if (assignment.kind() == AssignmentKind.FK_REFERENCE) {

                return false;
            }
        }
        return true;
    }

    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    private BulkResult<E> patchBySingleStatement(
        final EntityManager entityManager, final List<ScalarAssignment> assignments, final FilterRequest filter) {

        final CriteriaBuilder builder = entityManager.getCriteriaBuilder();
        final CriteriaUpdate<E> update = builder.createCriteriaUpdate(entityClass());
        final Root<E> root = update.from(entityClass());

        for (final ScalarAssignment assignment: assignments) {

            update.set(resolvePath(root, assignment.attributePath()), assignment.value());
        }
        final Predicate predicate = FilteredWritePredicateBuilder.build(filter, root, builder);

        if (predicate != null) {

            update.where(predicate);
        }
        final int affected = entityManager.createQuery(update).executeUpdate();
        entityManager.flush();
        entityManager.clear();
        return BulkResult.filtered(affected);
    }

    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    private static Path resolvePath(final Root<?> root, final String dottedPath) {

        final String[] segments = dottedPath.split("\\.");
        Path path = root;

        for (final String segment: segments) {

            path = path.get(segment);
        }
        return path;
    }

    private BulkResult<E> patchByLoadAndApply(
        final EntityManager entityManager, final Patch patch, final FilterRequest filter,
        final FilteredWriteBounds bounds, final PatchApplier<E> applier,
        final @Nullable Specification<E> writableRows) {

        final List<E> rows
            = FilteredWriteRowLoader.loadWithin(entityManager, entityClass(), filter, bounds, writableRows);

        for (final E row: rows) {

            entityManager.merge(PatchDispatcher.dispatch(patch, row, applier));
        }
        entityManager.flush();
        return BulkResult.filtered(rows.size());
    }
}
