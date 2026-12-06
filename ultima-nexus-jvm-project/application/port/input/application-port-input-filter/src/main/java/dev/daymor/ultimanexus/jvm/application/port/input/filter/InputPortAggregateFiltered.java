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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregatableFiltered;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortAggregateFiltered;

/**
 * Ready-to-use input port for filter-aware aggregation, providing
 * a default implementation of {@link AggregatableFiltered} that
 * delegates to an {@link OutputPortAggregateFiltered}.
 *
 * {@snippet :
 * @Service
 * @RequiredArgsConstructor
 * public class SaleService implements InputPortAggregateFiltered<UUID> {
 *
 *     private final SaleRepository repository;
 *
 *     @Override
 *     public OutputPortAggregateFiltered<UUID> getOutputPortAggregateFiltered() {
 *
 *         return repository;
 *     }
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        AggregatableFiltered
 * @see        OutputPortAggregateFiltered
 * @since      0.9.0
 */
public interface InputPortAggregateFiltered<I extends Comparable<? super I> & Serializable>
    extends AggregatableFiltered<I> {

    /**
     * Returns the output port the input port delegates to.
     *
     * @return the output port.
     */
    OutputPortAggregateFiltered<I> getOutputPortAggregateFiltered();

    @Override
    default
        List<Map<String, @Nullable Object>> aggregate(final AggregateRequest aggregate, final FilterRequest filter) {

        return getOutputPortAggregateFiltered().aggregate(aggregate, filter);
    }
}
