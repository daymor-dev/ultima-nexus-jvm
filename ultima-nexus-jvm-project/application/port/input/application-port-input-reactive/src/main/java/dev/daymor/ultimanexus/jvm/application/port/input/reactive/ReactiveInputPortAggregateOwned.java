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
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortAggregateFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortAggregateOwned;

/**
 * Reactive input port aggregating an owned entity's rows, taking the caller's scope as an
 * argument.
 *
 * <p>
 * The aggregate has to narrow on the same scope the listing does, or a caller learns the
 * totals of rows they may not read — which is the disclosure the listing itself prevents.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Map<String, Object>> mine = port.aggregate(scope, aggregate, filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortCountOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortAggregateOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveInputPortAggregateFiltered<I> {

    /**
     * Gets the scope-taking aggregate output port.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortAggregateOwned<I> getReactiveOutputPortAggregateOwned();

    /**
     * Satisfies the unowned contract with the same port, which also fulfils it.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveOutputPortAggregateFiltered<I> getReactiveOutputPortAggregateFiltered() {

        return getReactiveOutputPortAggregateOwned();
    }

    /**
     * Groups the rows the caller may reach that also match the filter.
     *
     * @param  scope     The caller's resolved scope.
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting one named-value row per group.
     */
    @Override
    default Flow.Publisher<Map<String, @Nullable Object>> aggregate(
        final OwnershipScope scope, final AggregateRequest aggregate, final FilterRequest filter) {

        return getReactiveOutputPortAggregateOwned().aggregate(scope, aggregate, filter);
    }
}
