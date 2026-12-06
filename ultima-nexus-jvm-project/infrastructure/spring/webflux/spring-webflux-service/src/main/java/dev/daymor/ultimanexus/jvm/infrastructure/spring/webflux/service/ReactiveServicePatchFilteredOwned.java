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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The owned peer of {@link ReactiveServicePatchFiltered}: a call that names no scope acts as the caller's own,
 * and every scoped call reads and patches only the rows the caller may write.
 *
 * {@snippet :
 *
 * @Service
 * public class ReminderService implements ReactiveServicePatchFilteredOwned<UUID, Reminder> {
 *
 *     // the scope resolver, the owned find and the owned single-row patch
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveServicePatchFiltered
 * @since      0.9.0
 */
public interface ReactiveServicePatchFilteredOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveServicePatchFiltered<I, M>, ReactiveServicePatchByIdOwned<I, M> {

    @Override
    default Flow.Publisher<BulkResult<M>> patchAllFiltered(
        final Patch patch, final FilterRequest filter, final PatchApplier<M> applier, final BulkLimits limits) {

        return asActor(scope -> patchAllFiltered(scope, patch, filter, applier, limits),
            () -> ReactiveServicePatchFiltered.super.patchAllFiltered(patch, filter, applier, limits));
    }
}
