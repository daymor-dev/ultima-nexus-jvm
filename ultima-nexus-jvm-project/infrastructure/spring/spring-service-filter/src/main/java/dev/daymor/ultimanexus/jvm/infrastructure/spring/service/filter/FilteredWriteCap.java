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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;

/**
 * Refuses a predicate-driven write that touched more rows than one request may write.
 *
 * <p>
 * The cap is {@link BulkLimits#maxAffectedRows()}: the per-entity {@code @Bulk(maxAffectedRows)}, the global
 * {@code ultima-nexus.bulk.safety.max-affected-rows} and a lower {@code Prefer: max-affected=N}. The refusal
 * is thrown inside the write's transaction, so the rows already changed are rolled back and the caller gets
 * the {@code 422} of every other safety refusal.
 * </p>
 *
 * {@snippet :
 *
 * return FilteredWriteCap.enforce(port.deleteAllFiltered(filter, limits), limits);
 * }
 *
 * @author Malcolm Rozé
 * @see    FilteredWriteDryRun
 * @since  0.9.0
 */
final class FilteredWriteCap {

    private FilteredWriteCap() {

        // Not instantiable
    }

    /**
     * Returns the result when it is within the cap.
     *
     * @param  <T>                          the type the result reports.
     * @param  result                       the aggregate result of the write.
     * @param  limits                       the resolved per-request caps.
     * @return                              {@code result}, unchanged.
     * @throws BulkSafetyViolationException when the write affected more rows than the cap allows.
     */
    static <T> BulkResult<T> enforce(final BulkResult<T> result, final BulkLimits limits) {

        if (result.affectedRows() > limits.maxAffectedRows()) {

            throw new BulkSafetyViolationException("The filter matches "
                + result.affectedRows()
                + " rows, more than the "
                + limits.maxAffectedRows()
                + " one request may write; narrow the filter or bound it with ?limit=N&order=<column>");
        }
        return result;
    }
}
