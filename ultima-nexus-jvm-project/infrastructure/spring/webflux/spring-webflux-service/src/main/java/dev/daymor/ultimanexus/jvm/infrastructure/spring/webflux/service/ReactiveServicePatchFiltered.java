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
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring service interface for the predicate-driven bulk patch ({@code PATCH_FILTERED}): the matching
 * rows are read through the filtered find and the one patch document is applied to each through the entity's
 * own {@code applyPatchById}, in one transaction (see {@link ReactiveFilteredWrites}).
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Item>> result = service.patchAllFiltered(patch, filter, applier, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveFilteredWrites
 * @since      0.9.0
 */
public interface ReactiveServicePatchFiltered<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends ReactiveInputPortPatchFiltered<I, M>, ReactiveInputPortFindAllFiltered<I, M>,
    ReactiveInputPortApplyPatchById<I, M>, ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<BulkResult<M>> patchAllFiltered(
        final Patch patch, final FilterRequest filter, final PatchApplier<M> applier, final BulkLimits limits) {

        return patchAllFiltered(OwnershipScope.closed(), patch, filter, applier, limits);
    }

    @Override
    default Flow.Publisher<BulkResult<M>> patchAllFiltered(
        final OwnershipScope scope, final Patch patch, final FilterRequest filter, final PatchApplier<M> applier,
        final BulkLimits limits) {

        return ReactiveFilteredWrites.<I, M, M>run(query -> findAll(scope.writable(), filter, query),
            row -> applyPatchById(scope, row.getId(), patch, applier, snapshot -> true), limits, getWriteTransaction());
    }
}
