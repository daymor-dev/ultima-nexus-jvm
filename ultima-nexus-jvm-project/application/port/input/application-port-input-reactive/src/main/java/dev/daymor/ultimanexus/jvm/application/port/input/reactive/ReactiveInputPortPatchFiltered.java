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
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the predicate-driven bulk patch ({@code PATCH_FILTERED}).
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortPatchFiltered}: the one patch document is applied to every
 * row the filter matches and one {@link BulkResult} reports how many. The publisher emits exactly one result.
 * The scope-taking overload is the one the controller calls; an entity without row ownership ignores the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Note>> result = port.patchAllFiltered(patch, filter, applier, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortPatchFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Applies the patch to every row the filter matches.
     *
     * @param  patch   the patch document every matched row takes.
     * @param  filter  the filter selecting the rows.
     * @param  applier the entity's patch applier.
     * @param  limits  the resolved per-request caps and write bounds.
     * @return         a publisher emitting the single aggregate result.
     */
    Flow.Publisher<BulkResult<M>>
        patchAllFiltered(Patch patch, FilterRequest filter, PatchApplier<M> applier, BulkLimits limits);

    /**
     * Applies the patch to every row the filter matches among those the caller may write.
     *
     * @param  scope   the acting scope.
     * @param  patch   the patch document every matched row takes.
     * @param  filter  the filter selecting the rows.
     * @param  applier the entity's patch applier.
     * @param  limits  the resolved per-request caps and write bounds.
     * @return         a publisher emitting the single aggregate result.
     */
    default Flow.Publisher<BulkResult<M>> patchAllFiltered(
        final OwnershipScope scope, final Patch patch, final FilterRequest filter, final PatchApplier<M> applier,
        final BulkLimits limits) {

        return patchAllFiltered(patch, filter, applier, limits);
    }
}
