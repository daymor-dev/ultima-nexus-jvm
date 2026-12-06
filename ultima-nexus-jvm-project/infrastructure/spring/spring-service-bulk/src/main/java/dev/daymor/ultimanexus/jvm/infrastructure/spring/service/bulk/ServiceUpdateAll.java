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
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWriteGuarded;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWritePreparation;

/**
 * Service-layer mixin for the body-driven bulk full-replacement
 * update use case, implementing {@link InputPortUpdateAll} with
 * the three-phase pipeline.
 *
 * <p>
 * The default {@link #updateAll(BulkRequest, BulkLimits)}
 * implementation: (1) rejects an over-cap request via
 * {@link BulkRequestPreconditions}; (2) runs each item through the
 * single-row {@link OutputPortUpdateById} under the transaction
 * boundary dictated by the effective {@link BulkStrategy} — an
 * item that carries no identifier is reported {@code FAILED} with
 * HTTP 400 rather than persisted; (3) wraps the per-item outcomes
 * in a {@link BulkResult}. The transaction boundary is supplied by
 * the {@link BulkTransactionExecutor} returned from
 * {@link #getBulkTransactionExecutor()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements ServiceUpdateAll<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     private final BulkTransactionExecutor bulkTransactionExecutor;
 *
 *     @Override
 *     public OutputPortUpdateById<UUID, Company> getOutputPortUpdateById() {
 *
 *         return repository;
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
 * @see        InputPortUpdateAll
 * @see        BulkTransactionExecutor
 * @since      0.9.0
 */
public interface ServiceUpdateAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortUpdateAll<I, M>, ServiceWriteGuarded<I, M>, ServiceWritePreparation<I, M> {

    /**
     * Returns the single-row output port the bulk-update pipeline
     * delegates each item to.
     *
     * @return the single-row update port; never {@code null}.
     */
    OutputPortUpdateById<I, M> getOutputPortUpdateById();

    /**
     * Returns the executor that demarcates the per-item transaction
     * boundary for the bulk-update pipeline. The generated service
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

    @Override
    default BulkResult<M> updateAll(final BulkRequest<M> request, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultBulkStrategy());
        final List<BulkItemOutcome<M>> outcomes
            = getBulkTransactionExecutor().execute(strategy, request.items().size(), index -> {

                final M model = request.items().get(index);
                final I id = model.getId();

                if (id == null) {

                    throw new InvalidInputException("Bulk update item at index "
                        + index
                        + " carries no identifier — every replacement item must specify the row it replaces");
                }
                final M prepared = prepareUpdate(id, model);

                checkWrite(new WriteAttempt.Update<>(prepared));
                final M updated = getOutputPortUpdateById().updateById(id, prepared);
                return BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.UPDATED, updated);
            }, (index, error) -> BulkItemOutcome.failure(index, request.clientIdAt(index), BulkItemErrors.from(error)),
                index -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.SKIPPED, null));
        return BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(outcomes, null));
    }
}
