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

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input port for the body-driven bulk-create use case.
 *
 * <p>
 * A web adapter parses the {@code POST .../bulk} body into a
 * {@link BulkRequest} of new model instances and calls
 * {@link #saveAll(BulkRequest, BulkLimits)} with the resolved
 * {@link BulkLimits}. The implementation (an infrastructure
 * service) runs the three-phase pipeline: it validates the
 * request against the limits, opens the transaction boundary
 * dictated by the effective {@code BulkStrategy} (one transaction
 * for {@code ALL_OR_NOTHING}, a {@code REQUIRES_NEW} transaction
 * per item for {@code PARTIAL}, an outer transaction with
 * per-item savepoints for {@code BEST_EFFORT}), and delegates to
 * {@code OutputPortSaveAll} (batch) or the single-row
 * {@code OutputPortSave} (per item) accordingly. The returned
 * {@link BulkResult} carries one outcome per input item.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortSaveAll<UUID, Company> {
 *     // The infrastructure ServiceSaveAll mixin supplies the
 *     // transactional saveAll implementation.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortSaveAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Persists every item in {@code request}, honouring the
     * effective transaction strategy and the safety caps in
     * {@code limits}.
     *
     * @param  request the parsed bulk-create request; never
     *                 {@code null}.
     * @param  limits  the resolved per-request safety caps;
     *                 never {@code null}.
     * @return         the outcome envelope, one entry per input
     *                 item; never {@code null}.
     */
    BulkResult<M> saveAll(BulkRequest<M> request, BulkLimits limits);
}
