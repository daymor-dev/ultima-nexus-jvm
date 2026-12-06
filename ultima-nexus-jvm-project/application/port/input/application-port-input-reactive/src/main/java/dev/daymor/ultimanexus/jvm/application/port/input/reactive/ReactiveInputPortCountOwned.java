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
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortCountOwned;

/**
 * Reactive input port counting an owned entity's rows, taking the caller's scope as an
 * argument.
 *
 * <p>
 * The count has to narrow on the same scope the listing does, or a caller learns how many
 * rows exist that they may not read — which is the disclosure the listing itself prevents.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Long> mine = port.count(scope, filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortFindAllOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortCountOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveInputPortCountFiltered<I> {

    /**
     * Gets the scope-taking count output port.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortCountOwned<I> getReactiveOutputPortCountOwned();

    /**
     * Satisfies the unowned contract with the same port, which also fulfils it.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortCountFiltered<I> getReactiveOutputPortCountFiltered() {

        return getReactiveOutputPortCountOwned();
    }

    /**
     * Counts every row the caller may reach.
     *
     * @param  scope The caller's resolved scope.
     * @return       A publisher emitting the count.
     */
    @Override
    default Flow.Publisher<Long> count(final OwnershipScope scope) {

        return getReactiveOutputPortCountOwned().count(scope);
    }

    /**
     * Counts the rows the caller may reach that also match the filter.
     *
     * @param  scope  The caller's resolved scope.
     * @param  filter The framework-neutral filter request.
     * @return        A publisher emitting the count.
     */
    @Override
    default Flow.Publisher<Long> count(final OwnershipScope scope, final FilterRequest filter) {

        return getReactiveOutputPortCountOwned().count(scope, filter);
    }
}
