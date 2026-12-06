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

package dev.daymor.ultimanexus.jvm.adapter.input.filter;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortAggregateFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortAggregateFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterAggregateFiltered}: the typed
 * filter record folds into a {@link FilterRequest} via the input
 * {@link Adaptable} pipeline, the typed aggregate record folds into
 * an {@link AggregateRequest}, both are forwarded to the wired
 * input port, and the resulting rows are routed through the output
 * {@link Adaptable} pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterAggregateFilteredTest {

    @Test
    void shouldFoldTypedRecordsAndDelegateFilteredAggregate() {

        final FilterRequest foldedFilter = FilterRequest.empty();
        final AggregateRequest foldedAggregate = AggregateRequest.empty();
        final TypedFilterRequest typedFilter = () -> foldedFilter;
        final TypedAggregateRequest typedAggregate = () -> foldedAggregate;
        final List<Map<String, @Nullable Object>> rows = List.of(Map.of("total", 3L));
        final AtomicReference<AggregateRequest> capturedAggregate = new AtomicReference<>();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputPortAggregateFiltered<UUID> outputPort = (aggregate, filter) -> {

            capturedAggregate.set(aggregate);
            capturedFilter.set(filter);
            return rows;
        };
        final InputPortAggregateFiltered<UUID> port = () -> outputPort;
        final InputAdapterAggregateFiltered<TypedFilterRequest, TypedAggregateRequest, UUID,
            List<Map<String, @Nullable Object>>> adapter = new InputAdapterAggregateFiltered<>() {

                @Override
                public InputPortAggregateFiltered<UUID> getInputPortAggregateFiltered() {

                    return port;
                }

                @Override
                public
                    Adaptable<TypedFilterRequest, FilterRequest, List<Map<String, @Nullable Object>>>
                    aggregateFilteredInputAdapters() {

                    return Adaptable.from(TypedFilterRequest::toFilterRequest);
                }

                @Override
                public
                    Adaptable<List<Map<String, @Nullable Object>>, List<Map<String, @Nullable Object>>,
                        List<Map<String, @Nullable Object>>>
                    aggregateOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final List<Map<String, @Nullable Object>> out = adapter.aggregateFiltered(typedAggregate, typedFilter);

        assertThat(out).isSameAs(rows);
        assertThat(capturedAggregate.get()).isSameAs(foldedAggregate);
        assertThat(capturedFilter.get()).isSameAs(foldedFilter);
    }
}
