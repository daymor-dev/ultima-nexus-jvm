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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchDispatcher;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortPatchAll;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWriteGuarded;

/**
 * Service-layer mixin for the body-driven bulk partial-update use
 * case, implementing {@link InputPortPatchAll} with the
 * three-phase pipeline.
 *
 * <p>
 * The default {@link #patchAll(BulkRequest, List, BulkLimits)}
 * implementation: (1) rejects an over-cap request, and a request
 * whose {@code targetIds} size does not match {@code items()},
 * via {@link BulkRequestPreconditions} / an
 * {@link InvalidInputException}; (2) for index {@code i} loads the
 * row {@code targetIds.get(i)} via {@link OutputPortFindById},
 * applies {@code request.items().get(i)} through the per-entity
 * {@link PatchApplier} via {@link PatchDispatcher}, and persists
 * the merged result via {@link OutputPortSave} — a target that
 * does not exist is reported {@code FAILED} with HTTP 404 — all
 * under the transaction boundary dictated by the effective
 * {@link BulkStrategy}; (3) wraps the per-item outcomes in a
 * {@link BulkResult}. Keeping the loaded row managed for the
 * duration of the dispatch matters: a lazy JPA collection the
 * patch traverses would otherwise be detached. The transaction
 * boundary is supplied by the {@link BulkTransactionExecutor}
 * returned from {@link #getBulkTransactionExecutor()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements ServicePatchAll<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     private final CompanyPatchApplier patchApplier;
 *
 *     private final BulkTransactionExecutor bulkTransactionExecutor;
 *
 *     @Override
 *     public OutputPortFindById<UUID, Company> getOutputPortFindById() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public OutputPortSave<Company> getOutputPortSave() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public PatchApplier<Company> getPatchApplier() {
 *
 *         return patchApplier;
 *     }
 *
 *     @Override
 *     public Class<Company> getModelClass() {
 *
 *         return Company.class;
 *     }
 *
 *     @Override
 *     public BulkTransactionExecutor getBulkTransactionExecutor() {
 *
 *         return bulkTransactionExecutor;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        InputPortPatchAll
 * @see        BulkTransactionExecutor
 * @since      0.9.0
 */
public interface ServicePatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortPatchAll<I, M>, ServiceWriteGuarded<I, M> {

    /**
     * Returns the output port used to load each target row before
     * applying its patch.
     *
     * @return the find port; never {@code null}.
     */
    OutputPortFindById<I, M> getOutputPortFindById();

    /**
     * Returns the output port used to persist each merged result.
     *
     * @return the save port; never {@code null}.
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Returns the per-entity patch applier used to apply each
     * document to its loaded target.
     *
     * @return the patch applier; never {@code null}.
     */
    PatchApplier<M> getPatchApplier();

    /**
     * Returns the model class — used to build
     * {@link NotFoundException} diagnostics when a target id does
     * not resolve.
     *
     * @return the model class; never {@code null}.
     */
    Class<M> getModelClass();

    /**
     * Returns the executor that demarcates the per-item transaction
     * boundary for the bulk-patch pipeline. The generated service
     * supplies the {@link BulkTransactionExecutor} bean of its own
     * application context via constructor injection.
     *
     * @return the bulk transaction executor; never {@code null}.
     */
    BulkTransactionExecutor getBulkTransactionExecutor();

    /**
     * Returns the default transaction strategy for this entity. The
     * default is {@link BulkStrategy#PARTIAL}; generated services
     * override it when the annotation requests another default.
     *
     * @return the configured default strategy; never {@code null}.
     */
    default BulkStrategy defaultBulkStrategy() {

        return BulkStrategy.PARTIAL;
    }

    /**
     * Loads the row a patch document targets and applies the document to it.
     *
     * <p>
     * Runs once per item, inside that item's transaction, so the loaded row
     * stays managed while the document is applied.
     * </p>
     *
     * @param  id                the targeted row's identifier.
     * @param  patch             the patch document for that row.
     * @return                   the merged model to store.
     * @throws NotFoundException when no row carries that identifier.
     */
    default M patchedTarget(final I id, final Patch patch) {

        final M target
            = getOutputPortFindById().findById(id).orElseThrow(() -> new NotFoundException(getModelClass(), id));
        return PatchDispatcher.dispatch(patch, target, getPatchApplier());
    }

    @Override
    default BulkResult<M> patchAll(final BulkRequest<Patch> request, final List<I> targetIds, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        BulkRequestPreconditions.requireParallelTargets(request.items().size(), targetIds.size());
        final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultBulkStrategy());
        final List<BulkItemOutcome<M>> outcomes
            = getBulkTransactionExecutor().execute(strategy, request.items().size(), index -> {

                final M merged = patchedTarget(targetIds.get(index), request.items().get(index));
                checkWrite(new WriteAttempt.Update<>(merged));
                final M saved = getOutputPortSave().save(merged);
                return BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.UPDATED, saved);
            }, (index, error) -> BulkItemOutcome.failure(index, request.clientIdAt(index), BulkItemErrors.from(error)),
                index -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.SKIPPED, null));
        return BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(outcomes, null));
    }
}
