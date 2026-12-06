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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the body-driven bulk-replace use case.
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortUpdateAll}: it replaces the row each item names and emits
 * one {@link BulkResult} with a per-item outcome. The publisher emits exactly one result; a request refused as
 * a whole (over the item cap, or a strict request with a failed item) signals an error instead. The
 * scope-taking overload is the one the controller calls; an entity without row ownership ignores the scope.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Company>> result = port.updateAll(request, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortUpdateAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Replaces the row each item names.
     *
     * @param  request the replacement items, each carrying the identifier of the row it replaces.
     * @param  limits  the resolved per-request caps.
     * @return         a publisher emitting the single result.
     */
    Flow.Publisher<BulkResult<M>> updateAll(BulkRequest<M> request, BulkLimits limits);

    /**
     * Replaces the rows the caller may write.
     *
     * @param  scope   the acting scope; ignored by an entity without row ownership.
     * @param  request the replacement items.
     * @param  limits  the resolved per-request caps.
     * @return         a publisher emitting the single result.
     */
    default Flow.Publisher<BulkResult<M>> updateAll(
        final OwnershipScope scope, final BulkRequest<M> request, final BulkLimits limits) {

        return updateAll(request, limits);
    }
}
