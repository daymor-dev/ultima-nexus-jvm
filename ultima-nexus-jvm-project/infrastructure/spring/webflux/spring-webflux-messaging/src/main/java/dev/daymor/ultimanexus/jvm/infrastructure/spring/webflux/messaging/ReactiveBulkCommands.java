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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.io.Serializable;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The bulk commands a {@link ReactiveBulkCommandDispatcher} drives, each a plain function with the limits and, for an
 * owned entity, the scope already applied, so the dispatcher never branches on ownership.
 *
 * @param  <I>       the entity identifier type.
 * @param  <M>       the entity model type.
 * @param  saveAll   the save-all command, absent when not carried.
 * @param  updateAll the update-all command, absent when not carried.
 * @param  deleteAll the delete-all-by-id command, absent when not carried.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record ReactiveBulkCommands<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>(
    Optional<Function<BulkRequest<M>, Flow.Publisher<BulkResult<M>>>> saveAll,
    Optional<Function<BulkRequest<M>, Flow.Publisher<BulkResult<M>>>> updateAll,
    Optional<Function<List<I>, Flow.Publisher<BulkResult<I>>>> deleteAll) {

    static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> ReactiveBulkCommands<I, M>
        unscoped(final ReactiveBulkPorts<I, M> ports, final BulkLimits limits) {

        return new ReactiveBulkCommands<>(
            Optional.ofNullable(ports.saveAll()).map(port -> request -> port.saveAll(request, limits)),
            Optional.ofNullable(ports.updateAll()).map(port -> request -> port.updateAll(request, limits)),
            Optional.ofNullable(ports.deleteAll()).map(port -> ids -> port.deleteAllById(ids, limits)));
    }

    static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> ReactiveBulkCommands<I, M>
        scoped(final ReactiveOwnedBulkPorts<I, M> ports, final OwnershipScope scope, final BulkLimits limits) {

        return new ReactiveBulkCommands<>(
            Optional.ofNullable(ports.saveAll()).map(port -> request -> port.saveAll(scope, request, limits)),
            Optional.ofNullable(ports.updateAll()).map(port -> request -> port.updateAll(scope, request, limits)),
            Optional.ofNullable(ports.deleteAll()).map(port -> ids -> port.deleteAllById(scope, ids, limits)));
    }
}
