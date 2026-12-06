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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the body-driven bulk-patch use case.
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortPatchAll}: item {@code n} of the request patches the row
 * {@code targetIds[n]} names, and one {@link BulkResult} reports a per-item outcome. The publisher emits
 * exactly one result; a request refused as a whole signals an error instead. The scope-taking overload is the
 * one the controller calls; an entity without row ownership ignores the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Company>> result = port.patchAll(request, targetIds, applier, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortPatchAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Patches the row each target id names.
     *
     * @param  request   the patches, one per target.
     * @param  targetIds the identifiers of the rows to patch, parallel to the items.
     * @param  applier   applies a patch to a loaded row.
     * @param  limits    the resolved per-request caps.
     * @return           a publisher emitting the single result.
     */
    Flow.Publisher<BulkResult<M>>
        patchAll(BulkRequest<Patch> request, List<I> targetIds, PatchApplier<M> applier, BulkLimits limits);

    /**
     * Patches the rows the caller may write.
     *
     * @param  scope     the acting scope; ignored by an entity without row ownership.
     * @param  request   the patches, one per target.
     * @param  targetIds the identifiers of the rows to patch, parallel to the items.
     * @param  applier   applies a patch to a loaded row.
     * @param  limits    the resolved per-request caps.
     * @return           a publisher emitting the single result.
     */
    default Flow.Publisher<BulkResult<M>> patchAll(
        final OwnershipScope scope, final BulkRequest<Patch> request, final List<I> targetIds,
        final PatchApplier<M> applier, final BulkLimits limits) {

        return patchAll(request, targetIds, applier, limits);
    }
}
