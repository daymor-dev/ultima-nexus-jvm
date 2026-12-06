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

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortCountFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterCountFiltered}: the typed
 * filter record folds into a {@link FilterRequest} via the input
 * {@link Adaptable} pipeline, the wired input port returns the
 * matching count, and the {@code long} is routed through the
 * output {@link Adaptable} pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterCountFilteredTest {

    /** Row count returned by the stub port. */
    private static final long COUNT = 7L;

    @Test
    void shouldFoldTypedRecordAndDelegateFilteredCount() {

        final FilterRequest folded = FilterRequest.empty();
        final TypedFilterRequest typed = () -> folded;
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputPortCountFiltered<UUID> outputPort = filter -> {

            capturedFilter.set(filter);
            return COUNT;
        };
        final InputPortCountFiltered<UUID> port = () -> outputPort;
        final InputAdapterCountFiltered<TypedFilterRequest, UUID, Long> adapter = new InputAdapterCountFiltered<>() {

            @Override
            public InputPortCountFiltered<UUID> getInputPortCountFiltered() {

                return port;
            }

            @Override
            public Adaptable<TypedFilterRequest, FilterRequest, Long> countFilteredInputAdapters() {

                return Adaptable.from(TypedFilterRequest::toFilterRequest);
            }

            @Override
            public Adaptable<Long, Long, Long> countOutputAdapters() {

                return Adaptable.identity();
            }
        };

        final Long out = adapter.countFiltered(typed);

        assertThat(out).isEqualTo(COUNT);
        assertThat(capturedFilter.get()).isSameAs(folded);
    }
}
