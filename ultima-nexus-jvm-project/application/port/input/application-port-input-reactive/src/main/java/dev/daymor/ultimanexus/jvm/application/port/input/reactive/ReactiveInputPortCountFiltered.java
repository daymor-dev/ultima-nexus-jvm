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

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortCountFiltered;

/**
 * Reactive input port for counting entities non-blockingly.
 *
 * <p>
 * The reactive peer of the blocking filtered count input port: each method
 * returns a {@link Flow.Publisher} emitting a single {@link Long} and
 * delegates to the reactive count output port. It supplies the total a
 * reactive page needs without materialising the page.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> total = reactiveInputPortCountFiltered.count(filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortCountFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Gets the reactive output port for the filtered count surface.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortCountFiltered<I> getReactiveOutputPortCountFiltered();

    /**
     * Counts every entity reactively.
     *
     * @return A publisher emitting the single total count.
     */
    default Flow.Publisher<Long> count() {

        return getReactiveOutputPortCountFiltered().count();
    }

    /**
     * Counts the entities matching the filter reactively.
     *
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the single matching count.
     */
    default Flow.Publisher<Long> count(final FilterRequest filter) {

        return getReactiveOutputPortCountFiltered().count(filter);
    }

    /**
     * Counts every row, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope The caller's resolved scope, unused here.
     * @return       A publisher emitting the count.
     */
    default Flow.Publisher<Long> count(final OwnershipScope scope) {

        return count();
    }

    /**
     * Counts the rows matching the filter, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope, which keeps the decision in the port
     * rather than in a branch at every controller.
     * </p>
     *
     * @param  scope  The caller's resolved scope, unused here.
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the count.
     */
    default Flow.Publisher<Long> count(final OwnershipScope scope, final FilterRequest filter) {

        return count(filter);
    }
}
