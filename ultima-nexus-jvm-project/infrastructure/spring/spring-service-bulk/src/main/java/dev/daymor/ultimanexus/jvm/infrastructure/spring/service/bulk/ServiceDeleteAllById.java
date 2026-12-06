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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortDeleteAllById;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceDeleteCascade;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWriteGuarded;

/**
 * Service-layer mixin for the body-driven bulk delete-by-IDs use
 * case, implementing {@link InputPortDeleteAllById} with the
 * three-phase pipeline.
 *
 * <p>
 * The default {@link #deleteAllById(List, BulkLimits)}
 * implementation: (1) rejects an over-cap request via
 * {@link BulkRequestPreconditions}; (2) for each identifier checks
 * existence via {@link OutputPortExistsById} — an identifier that
 * matches no row is reported {@code SKIPPED} (the delete is a
 * deliberate no-op), an existing row is removed via
 * {@link OutputPortDeleteById} and reported {@code DELETED} — all
 * under the transaction boundary dictated by the effective
 * {@link BulkStrategy} (which defaults to {@link BulkStrategy#PARTIAL}
 * for a delete-by-IDs request; a per-request {@code strategyOverride}
 * is honoured but a body-only delete carries none, so the entity
 * default applies); (3) wraps the per-id outcomes in a
 * {@link BulkResult}. The transaction boundary is supplied by the
 * {@link BulkTransactionExecutor} returned from
 * {@link #getBulkTransactionExecutor()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements ServiceDeleteAllById<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     private final BulkTransactionExecutor bulkTransactionExecutor;
 *
 *     @Override
 *     public OutputPortExistsById<UUID> getOutputPortExistsById() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public OutputPortDeleteById<UUID> getOutputPortDeleteById() {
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
 * @param  <M> The model type, which the entity's write guards are typed with.
 * @author     Malcolm Rozé
 * @see        InputPortDeleteAllById
 * @see        BulkTransactionExecutor
 * @since      0.9.0
 */
public interface ServiceDeleteAllById<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortDeleteAllById<I>, ServiceWriteGuarded<I, M>, ServiceDeleteCascade<I> {

    /**
     * Returns the output port used to test whether an identifier
     * resolves to a row before attempting its delete.
     *
     * @return the exists port; never {@code null}.
     */
    OutputPortExistsById<I> getOutputPortExistsById();

    /**
     * Returns the single-row output port the delete pipeline
     * delegates each identifier to.
     *
     * @return the single-row delete port; never {@code null}.
     */
    OutputPortDeleteById<I> getOutputPortDeleteById();

    /**
     * Returns the executor that demarcates the per-item transaction
     * boundary for the bulk-delete pipeline. The generated service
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
    default BulkResult<I> deleteAllById(final List<I> ids, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(ids.size(), limits);
        final List<BulkItemOutcome<I>> outcomes
            = getBulkTransactionExecutor().execute(defaultBulkStrategy(), ids.size(), index -> {

                final I id = ids.get(index);

                if (!getOutputPortExistsById().existsById(id)) {

                    return BulkItemOutcome.success(index, null, BulkItemStatus.SKIPPED, id);
                }
                checkWrite(new WriteAttempt.Delete<>(id));
                cascadeDelete(id, () -> getOutputPortDeleteById().deleteById(id));
                return BulkItemOutcome.success(index, null, BulkItemStatus.DELETED, id);
            }, (index, error) -> BulkItemOutcome.failure(index, null, BulkItemErrors.from(error)),
                index -> BulkItemOutcome.success(index, null, BulkItemStatus.SKIPPED, ids.get(index)));
        return BulkResult.of(outcomes, null);
    }
}
