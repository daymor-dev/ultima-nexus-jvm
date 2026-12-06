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

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.filter.InputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterUpdateFiltered}: the inbound
 * template runs through the input {@link Adaptable} pipeline, the
 * typed filter record folds into a {@link FilterRequest}, the
 * wired input port is called with the supplied {@link BulkLimits},
 * and the resulting {@link BulkResult} is shaped into a
 * {@link BulkResponseBody} routed through the output pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterUpdateFilteredTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per bulk request. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Affected-row count returned by the stub port. */
    private static final int AFFECTED = 3;

    /** Sample template DTO name. */
    private static final String NAME = "Acme";

    @Test
    void shouldFoldTypedRecordAndDelegateFilteredUpdate() {

        final FilterRequest folded = FilterRequest.empty();
        final TypedFilterRequest typed = () -> folded;
        final AtomicReference<TestIdentifiable<UUID>> capturedTemplate = new AtomicReference<>();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final AtomicReference<BulkLimits> capturedLimits = new AtomicReference<>();
        final BulkResult<TestIdentifiable<UUID>> portResult = BulkResult.filtered(AFFECTED);
        final OutputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> outputPort = (template, filter, limits) -> {

            capturedTemplate.set(template);
            capturedFilter.set(filter);
            capturedLimits.set(limits);
            return portResult;
        };
        final InputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;
        final InputAdapterUpdateFiltered<TypedFilterRequest, UUID, UUID, String, TestIdentifiable<UUID>,
            BulkResponseBody> adapter = new InputAdapterUpdateFiltered<>() {

                @Override
                public InputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> getInputPortUpdateFiltered() {

                    return port;
                }

                @Override
                public Adaptable<String, TestIdentifiable<UUID>, BulkResponseBody> updateFilteredInputAdapters() {

                    return Adaptable.from(name -> new TestIdentifiable<>(null, name));
                }

                @Override
                public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> updateFilteredOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final BulkResponseBody out = adapter.updateAllFiltered(typed, NAME, LIMITS, BulkReturnRepresentation.FULL);

        assertThat(out.affectedRows()).isEqualTo(AFFECTED);
        assertThat(capturedTemplate.get().name()).isEqualTo(NAME);
        assertThat(capturedFilter.get()).isSameAs(folded);
        assertThat(capturedLimits.get()).isSameAs(LIMITS);
    }
}
