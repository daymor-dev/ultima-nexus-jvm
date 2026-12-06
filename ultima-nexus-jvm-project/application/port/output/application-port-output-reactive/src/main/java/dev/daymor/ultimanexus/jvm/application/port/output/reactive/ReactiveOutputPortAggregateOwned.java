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
import java.util.Map;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Reactive output port aggregating the rows of an owned entity the caller may
 * reach.
 *
 * <p>
 * An aggregate is a read like any other: a sum or a count taken over every
 * subject's rows discloses what the narrowed listing withholds. Like its count
 * peer it takes the scope as a parameter, because a reactive adapter cannot read
 * the caller from ambient state at the point it builds its query.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Map<String, Object>> mine = port.aggregate(scope, aggregate, filter);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortCountOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortAggregateOwned<I extends Comparable<? super I> & Serializable>
    extends ReactiveOutputPortAggregateFiltered<I> {

    /**
     * Groups the rows matching the filter within the caller's scope.
     *
     * @param  scope     The rows the caller may reach, resolved by the caller.
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting one named-value row per group.
     */
    Flow.Publisher<Map<String, @Nullable Object>>
        aggregate(OwnershipScope scope, AggregateRequest aggregate, FilterRequest filter);

    /**
     * Aggregates nothing, because no caller was named.
     *
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting the groups of an empty row set.
     */
    @Override
    default Flow.Publisher<Map<String, @Nullable Object>> aggregate(
        final AggregateRequest aggregate, final FilterRequest filter) {

        return aggregate(OwnershipScope.closed(), aggregate, filter);
    }
}
