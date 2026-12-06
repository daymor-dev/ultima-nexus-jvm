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

/**
 * Reactive output port for filter-aware aggregation.
 *
 * <p>
 * The reactive peer of the blocking aggregate output port: the adapter
 * translates the {@link AggregateRequest} into its native grouping language and
 * the {@link FilterRequest} into its native predicate language, then emits one
 * named-value row per group as a {@link Flow.Publisher}. The rows carry the
 * group-by paths and the projections' response keys, exactly as the blocking
 * surface returns them, so both stacks answer the same wire contract.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Map<String, Object>> rows = port.aggregate(
 *     AggregateRequest.of(List.of(AggregateProjection.parse("count()")), List.of("status")), FilterRequest.empty());
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortAggregateOwned
 * @since      0.9.0
 */
public interface ReactiveOutputPortAggregateFiltered<I extends Comparable<? super I> & Serializable> {

    /**
     * Groups the rows matching the filter and applies the requested projections.
     *
     * @param  aggregate The grouping and projections asked for.
     * @param  filter    The framework-neutral filter request.
     * @return           A publisher emitting one named-value row per group.
     */
    Flow.Publisher<Map<String, @Nullable Object>> aggregate(AggregateRequest aggregate, FilterRequest filter);
}
