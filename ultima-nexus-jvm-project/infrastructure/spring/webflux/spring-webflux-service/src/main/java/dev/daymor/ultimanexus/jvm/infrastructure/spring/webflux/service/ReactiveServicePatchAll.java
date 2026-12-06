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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Service-layer mixin for the reactive body-driven bulk-patch use case.
 *
 * <p>
 * Every item goes through the service's own single-row {@code applyPatchById}, so the load, the write guards
 * and the events of a single patch apply to each item. {@link ReactiveBulkWrites} adds only the sequencing, the
 * per-item outcomes and the transaction boundary of the effective bulk strategy.
 * </p>
 *
 * {@snippet :
 *
 * @Service
 * public class CompanyService
 *     implements ReactiveServicePatchById<UUID, Company>, ReactiveServicePatchAll<UUID, Company> {
 *
 *     // the output ports and the write transaction come with the patch mixin
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveBulkWrites
 * @since      0.9.0
 */
public interface ReactiveServicePatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortPatchAll<I, M>, ReactiveInputPortApplyPatchById<I, M>, ReactiveServiceBulk,
    ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<BulkResult<M>> patchAll(
        final BulkRequest<Patch> request, final List<I> targetIds, final PatchApplier<M> applier,
        final BulkLimits limits) {

        return ReactiveBulkWrites.patchAll(request, targetIds, limits, defaultBulkStrategy(),
            (id, patch) -> applyPatchById(id, patch, applier, snapshot -> true), getWriteTransaction());
    }
}
