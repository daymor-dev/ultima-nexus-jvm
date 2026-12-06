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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.filter;

import org.springframework.transaction.interceptor.TransactionAspectSupport;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;

/**
 * Applies {@code ?dryRun=true} semantics to a predicate-driven
 * filtered write: the write executes inside the service's
 * read-write transaction so the would-affect count is real, then
 * the transaction is marked rollback-only so nothing is persisted.
 *
 * <p>
 * Called by the {@code Service*Filtered} mixins after the data
 * layer has produced the {@link BulkResult}; the rollback happens
 * when Spring's transaction interceptor commits the surrounding
 * {@code @Transactional} method. When {@link BulkLimits#dryRun()}
 * is {@code false} this is a no-op and the write commits normally.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkLimits
 * @since  0.9.0
 */
final class FilteredWriteDryRun {

    /** Not instantiable — static helper only. */
    private FilteredWriteDryRun() {

        // Not instantiable
    }

    /**
     * Returns {@code result} unchanged; when {@code limits.dryRun()}
     * also marks the current transaction rollback-only so the
     * filtered write is previewed without persisting.
     *
     * @param  <T>    the item type carried by the result outcomes.
     * @param  result the data-layer result; never {@code null}.
     * @param  limits the resolved request limits; never
     *                {@code null}.
     * @return        {@code result}.
     */
    static <T> BulkResult<T> previewIfDryRun(final BulkResult<T> result, final BulkLimits limits) {

        if (limits.dryRun()) {

            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
        return result;
    }
}
