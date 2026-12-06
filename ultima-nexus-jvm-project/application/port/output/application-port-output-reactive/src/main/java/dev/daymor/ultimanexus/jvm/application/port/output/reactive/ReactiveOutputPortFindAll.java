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

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port for streaming a page of entities non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking find-all output port. Reactive
 * pagination is a stream rather than a materialised page: the adapter
 * applies the {@link FindAllQuery}'s ordering and window and emits the
 * matching models one at a time through the returned {@link Flow.Publisher}.
 * The total element count, when needed, is obtained separately through the
 * count port, so a page is never eagerly assembled in memory.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Company> page = reactiveOutputPortFindAll.findAll(query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortFindAll<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /**
     * Streams the models matching the query's ordering and page window.
     *
     * @param  query The pagination, ordering, and fetch plan.
     * @return       A publisher emitting the matching models.
     */
    Flow.Publisher<M> findAll(FindAllQuery<M> query);
}
