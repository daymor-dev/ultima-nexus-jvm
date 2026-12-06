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

/**
 * Reactive output port for counting entities non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking count output port: each method returns
 * a {@link Flow.Publisher} emitting a single {@link Long} count. It backs
 * the total-element count of a reactive page — the stream ports emit the
 * elements, this port emits the total — so the application layer assembles
 * pagination metadata without blocking a thread or materialising a page.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> total = reactiveOutputPortCountFiltered.count(filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveOutputPortCountFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Counts every entity.
     *
     * @return A publisher emitting the single total count.
     */
    Flow.Publisher<Long> count();

    /**
     * Counts the entities matching the filter.
     *
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the single matching count.
     */
    Flow.Publisher<Long> count(FilterRequest filter);
}
