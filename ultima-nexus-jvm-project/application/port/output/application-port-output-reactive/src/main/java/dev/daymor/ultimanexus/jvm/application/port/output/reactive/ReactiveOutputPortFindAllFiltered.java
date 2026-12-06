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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for streaming a filtered page of entities
 * non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking filtered find-all output port. The
 * adapter translates the framework-neutral {@link FilterRequest} into its
 * backend's query, applies the {@link FindAllQuery}'s ordering and window,
 * and streams the matching models through the returned
 * {@link Flow.Publisher}. The matching count, when needed, comes from the
 * count port, so no page is materialised in memory.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Company> page = reactiveOutputPortFindAllFiltered.findAll(filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindAllFiltered<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Streams the models matching the filter, ordering, and page window.
     *
     * @param  filter The framework-neutral filter request.
     * @param  query  The pagination, ordering, and fetch plan.
     * @return        A publisher emitting the matching models.
     */
    Flow.Publisher<M> findAll(FilterRequest filter, FindAllQuery<M> query);
}
