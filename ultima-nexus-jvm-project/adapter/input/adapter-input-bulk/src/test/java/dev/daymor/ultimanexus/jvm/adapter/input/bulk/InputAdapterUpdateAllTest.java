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

package dev.daymor.ultimanexus.jvm.adapter.input.bulk;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterUpdateAll}: the inbound items
 * run through the input pipeline, the wired input port is called
 * with the supplied {@link BulkLimits}, and the resulting
 * {@link BulkResult} is shaped into a {@link BulkResponseBody}
 * routed through the output pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterUpdateAllTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per bulk request. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Sample model name. */
    private static final String NAME = "Acme";

    @Test
    void shouldRunUpdateAllThroughItsInputPipelineAndInputPort() {

        final AtomicReference<BulkRequest<TestIdentifiable<UUID>>> capturedRequest = new AtomicReference<>();
        final AtomicReference<BulkLimits> capturedLimits = new AtomicReference<>();
        final UUID id = UUID.randomUUID();
        final BulkResult<TestIdentifiable<UUID>> portResult = BulkResult.of(
            List.of(BulkItemOutcome.success(0, null, BulkItemStatus.UPDATED, new TestIdentifiable<>(id, NAME))), null);
        final InputPortUpdateAll<UUID, TestIdentifiable<UUID>> port = (request, limits) -> {

            capturedRequest.set(request);
            capturedLimits.set(limits);
            return portResult;
        };
        final InputAdapterUpdateAll<UUID, UUID, TestIdentifiable<UUID>, TestIdentifiable<UUID>,
            BulkResponseBody> adapter = new InputAdapterUpdateAll<>() {

                @Override
                public InputPortUpdateAll<UUID, TestIdentifiable<UUID>> getInputPortUpdateAll() {

                    return port;
                }

                @Override
                public
                    Adaptable<BulkRequest<TestIdentifiable<UUID>>, BulkRequest<TestIdentifiable<UUID>>,
                        BulkResponseBody>
                    updateAllInputAdapters() {

                    return Adaptable.identity();
                }

                @Override
                public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> updateAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final BulkResponseBody out = adapter.updateAll(BulkRequest.of(List.of(new TestIdentifiable<>(id, NAME))),
            LIMITS, BulkReturnRepresentation.FULL);

        assertThat(out.successCount()).isEqualTo(1);
        assertThat(capturedRequest.get().items()).singleElement()
            .satisfies(entity -> assertThat(entity.getId()).isEqualTo(id));
        assertThat(capturedLimits.get()).isSameAs(LIMITS);
    }
}
