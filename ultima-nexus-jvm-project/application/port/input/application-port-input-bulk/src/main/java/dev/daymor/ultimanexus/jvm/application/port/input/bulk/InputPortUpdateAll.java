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
 * Input port for the body-driven bulk full-replacement-update use
 * case.
 *
 * <p>
 * A web adapter parses the {@code PUT .../bulk} body into a
 * {@link BulkRequest} of fully specified replacement models —
 * each carrying its identifier — and calls
 * {@link #updateAll(BulkRequest, BulkLimits)}. The implementation
 * (an infrastructure service) runs the same three-phase pipeline
 * as {@link InputPortSaveAll}: validate against {@code limits},
 * open the transaction boundary for the effective
 * {@code BulkStrategy}, then delegate to {@code OutputPortUpdateAll}
 * (batch) or the single-row {@code OutputPortUpdateById} (per
 * item). Items without an identifier are reported as failed in
 * the returned {@link BulkResult} rather than persisted.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class CompanyService implements InputPortUpdateAll<UUID, Company> {
 *     // The infrastructure ServiceUpdateAll mixin supplies the
 *     // transactional updateAll implementation.
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface InputPortUpdateAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Replaces every existing row matched by an item's
     * identifier with that item's state, honouring the effective
     * transaction strategy and the safety caps in {@code limits}.
     *
     * @param  request the parsed bulk-update request; never
     *                 {@code null}.
     * @param  limits  the resolved per-request safety caps;
     *                 never {@code null}.
     * @return         the outcome envelope, one entry per input
     *                 item; never {@code null}.
     */
    BulkResult<M> updateAll(BulkRequest<M> request, BulkLimits limits);
}
