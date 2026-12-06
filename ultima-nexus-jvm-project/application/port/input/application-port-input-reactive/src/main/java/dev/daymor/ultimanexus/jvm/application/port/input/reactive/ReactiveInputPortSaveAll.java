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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for the body-driven bulk-create use case.
 *
 * <p>
 * The reactive peer of the blocking {@code InputPortSaveAll}: it creates every item of a {@link BulkRequest}
 * and emits one {@link BulkResult} carrying a per-item outcome, so a refused item is reported in its own slot
 * rather than failing the request. The publisher emits exactly one result; a request that is refused as a whole
 * (over the item cap, or a strict request with a failed item) signals an error instead.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<BulkResult<Company>> result = port.saveAll(request, limits);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortSaveAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Creates every item of {@code request}.
     *
     * @param  request the model-side bulk-create request.
     * @param  limits  the resolved per-request safety caps.
     * @return         a publisher emitting the single {@link BulkResult}.
     */
    Flow.Publisher<BulkResult<M>> saveAll(BulkRequest<M> request, BulkLimits limits);
}
