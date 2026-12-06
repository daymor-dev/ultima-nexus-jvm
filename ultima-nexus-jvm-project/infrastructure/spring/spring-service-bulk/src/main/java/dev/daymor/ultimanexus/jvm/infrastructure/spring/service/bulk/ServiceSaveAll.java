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
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWriteGuarded;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceWritePreparation;

/**
 * Service-layer mixin for the body-driven bulk-create use case,
 * implementing {@link InputPortSaveAll} with the three-phase
 * pipeline.
 *
 * <p>
 * The default {@link #saveAll(BulkRequest, BulkLimits)}
 * implementation: (1) rejects an over-cap request via
 * {@link BulkRequestPreconditions}; (2) runs each item through the
 * single-row {@link OutputPortSave} under the transaction boundary
 * dictated by the effective {@link BulkStrategy} —
 * {@link BulkStrategy#ALL_OR_NOTHING} wraps the whole series in one
 * transaction (Hibernate batches the inserts at flush time per
 * {@code hibernate.jdbc.batch_size}; the first failure rolls
 * everything back, reporting that item {@code FAILED} and the rest
 * {@code SKIPPED}), {@link BulkStrategy#PARTIAL} gives each item
 * its own {@code REQUIRES_NEW} transaction, and
 * {@link BulkStrategy#BEST_EFFORT} takes a per-item savepoint
 * inside one outer transaction; (3) wraps the per-item outcomes in
 * a {@link BulkResult}. The transaction boundary is supplied by
 * the {@link BulkTransactionExecutor} returned from
 * {@link #getBulkTransactionExecutor()}.
 * </p>
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class CompanyService implements ServiceSaveAll<UUID, Company> {
 *
 *     private final CompanyRepository repository;
 *
 *     private final BulkTransactionExecutor bulkTransactionExecutor;
 *
 *     @Override
 *     public OutputPortSave<Company> getOutputPortSave() {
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
 * @see        InputPortSaveAll
 * @see        BulkTransactionExecutor
 * @since      0.9.0
 */
public interface ServiceSaveAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends InputPortSaveAll<I, M>, ServiceWriteGuarded<I, M>, ServiceWritePreparation<I, M> {

    /**
     * Returns the single-row output port the bulk-create pipeline
     * delegates each item to.
     *
     * @return the single-row save port; never {@code null}.
     */
    OutputPortSave<M> getOutputPortSave();

    /**
     * Returns the executor that demarcates the per-item transaction
     * boundary for the bulk-create pipeline. The generated service
     * supplies the {@link BulkTransactionExecutor} bean of its own
     * application context via constructor injection.
     *
     * @return the bulk transaction executor; never {@code null}.
     */
    BulkTransactionExecutor getBulkTransactionExecutor();

    /**
     * Returns the default transaction strategy for this entity —
     * the value resolved from {@code @Bulk(defaultStrategy = ...)}
     * and the {@code ultima-nexus.bulk.*} properties. The default
     * is {@link BulkStrategy#PARTIAL}; generated services override
     * it when the annotation requests a different default.
     *
     * @return the configured default strategy; never {@code null}.
     */
    default BulkStrategy defaultBulkStrategy() {

        return BulkStrategy.PARTIAL;
    }

    @Override
    default BulkResult<M> saveAll(final BulkRequest<M> request, final BulkLimits limits) {

        BulkRequestPreconditions.requireWithinItemCap(request.items().size(), limits);
        final BulkStrategy strategy = BulkStrategyResolver.resolve(request, defaultBulkStrategy());
        final List<BulkItemOutcome<M>> outcomes
            = getBulkTransactionExecutor().execute(strategy, request.items().size(), index -> {

                final M item = prepareCreate(request.items().get(index));

                checkWrite(new WriteAttempt.Create<>(item));
                final M saved = getOutputPortSave().save(item);
                return BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.CREATED, saved);
            }, (index, error) -> BulkItemOutcome.failure(index, request.clientIdAt(index), BulkItemErrors.from(error)),
                index -> BulkItemOutcome.success(index, request.clientIdAt(index), BulkItemStatus.SKIPPED, null));
        return BulkResultEnforcer.enforceStrictHandling(request, BulkResult.of(outcomes, null));
    }
}
