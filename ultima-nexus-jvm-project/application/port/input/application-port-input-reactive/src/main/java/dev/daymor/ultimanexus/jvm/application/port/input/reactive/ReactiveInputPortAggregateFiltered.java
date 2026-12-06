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

/**
 * Reactive input port for filter-aware aggregation.
 *
 * <p>
 * The reactive peer of the blocking aggregate input port: it delegates to the
 * reactive aggregate output port and emits one named-value row per group as a
 * {@link Flow.Publisher}, so a reactive transport answers {@code GET /aggregate}
 * with the same rows the blocking stack returns, without blocking a thread.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Map<String, Object>> rows = port.aggregate(aggregate, filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortAggregateOwned
 * @since      0.9.0
 */
public interface ReactiveInputPortAggregateFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Gets the reactive output port for the aggregate surface.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortAggregateFiltered<I> getReactiveOutputPortAggregateFiltered();

    /**
     * Groups the rows matching the filter reactively.
     *
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting one named-value row per group.
     */
    default Flow.Publisher<Map<String, @Nullable Object>> aggregate(
        final AggregateRequest aggregate, final FilterRequest filter) {

        return getReactiveOutputPortAggregateFiltered().aggregate(aggregate, filter);
    }

    /**
     * Groups the rows matching the filter, ignoring the scope.
     *
     * <p>
     * An entity declaring no ownership has no rows to narrow, so the scope is accepted and
     * discarded. The overload exists so one transport call site serves both kinds of entity:
     * the owned peer overrides it and honours the scope.
     * </p>
     *
     * @param  scope     The caller's resolved scope, unused here.
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting one named-value row per group.
     */
    default Flow.Publisher<Map<String, @Nullable Object>> aggregate(
        final OwnershipScope scope, final AggregateRequest aggregate, final FilterRequest filter) {

        return aggregate(aggregate, filter);
    }
}
