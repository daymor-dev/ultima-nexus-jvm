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
 * Reactive input port for the bulk-create use case of an owned entity.
 *
 * <p>
 * The caller's {@link OwnershipScope} is resolved once at the web boundary and handed in, so every item is
 * claimed for that caller: an item cannot be stored under another owner, and none is stored as a shared row.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Note>> result = port.saveAll(scope, request, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortSaveAll
 * @since      0.9.0
 */
public interface ReactiveInputPortSaveAllOwned<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends ReactiveInputPortSaveAll<I, M> {

    /**
     * Creates every item of {@code request} under {@code scope}.
     *
     * @param  scope   the caller's ownership scope.
     * @param  request the model-side bulk-create request.
     * @param  limits  the resolved per-request safety caps.
     * @return         a publisher emitting the single {@link BulkResult}.
     */
    Flow.Publisher<BulkResult<M>> saveAll(OwnershipScope scope, BulkRequest<M> request, BulkLimits limits);
}
