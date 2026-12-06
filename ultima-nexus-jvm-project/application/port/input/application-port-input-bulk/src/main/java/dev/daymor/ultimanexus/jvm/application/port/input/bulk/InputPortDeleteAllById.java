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

package dev.daymor.ultimanexus.jvm.application.port.input.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;

/**
 * Input port for the body-driven bulk delete-by-IDs use case.
 *
 * <p>
 * A web adapter parses the {@code DELETE .../bulk} body of the
 * form {@code {"ids": [...]}} and calls
 * {@link #deleteAllById(List, BulkLimits)} with the resolved
 * {@link BulkLimits}. The implementation (an infrastructure
 * service) validates the request against the limits, opens the
 * transaction boundary for the effective {@code BulkStrategy},
 * and delegates to {@code OutputPortDeleteAllById} (batch) or the
 * single-row {@code OutputPortDeleteById} (per id) accordingly.
 * The returned {@link BulkResult} carries one outcome per
 * supplied identifier; identifiers that match no row are reported
 * with {@code BulkItemStatus.SKIPPED}.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortDeleteAllById<UUID> {
 *     // The infrastructure ServiceDeleteAllById mixin supplies
 *     // the transactional deleteAllById implementation.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortDeleteAllById<I extends Comparable<? super I> & Serializable> {

    /**
     * Deletes every row identified by an entry in {@code ids},
     * honouring the effective transaction strategy and the
     * safety caps in {@code limits}.
     *
     * @param  ids    the identifiers of the rows to delete;
     *                never {@code null}.
     * @param  limits the resolved per-request safety caps; never
     *                {@code null}.
     * @return        the outcome envelope, one entry per
     *                supplied identifier; never {@code null}.
     */
    BulkResult<I> deleteAllById(List<I> ids, BulkLimits limits);
}
