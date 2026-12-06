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
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterSaveAll}: the inbound DTO
 * items run through the input pipeline, the wired input port is
 * called with the supplied {@link BulkLimits}, and the
 * {@link BulkResult} the port returns is handed straight back to
 * the controller.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterSaveAllTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per bulk request. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Sample inbound DTO name. */
    private static final String NAME = "Acme";

    @Test
    void shouldRunSaveAllThroughItsInputPipelineAndInputPort() {

        final AtomicReference<BulkRequest<TestIdentifiable<UUID>>> capturedRequest = new AtomicReference<>();
        final AtomicReference<BulkLimits> capturedLimits = new AtomicReference<>();
        final BulkResult<TestIdentifiable<UUID>> portResult = BulkResult.of(List.of(
            BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, new TestIdentifiable<>(UUID.randomUUID(), NAME))),
            null);
        final InputPortSaveAll<UUID, TestIdentifiable<UUID>> port = (request, limits) -> {

            capturedRequest.set(request);
            capturedLimits.set(limits);
            return portResult;
        };
        final InputAdapterSaveAll<UUID, UUID, String, TestIdentifiable<UUID>, BulkResponseBody> adapter
            = new InputAdapterSaveAll<>() {

                @Override
                public InputPortSaveAll<UUID, TestIdentifiable<UUID>> getInputPortSaveAll() {

                    return port;
                }

                @Override
                public
                    Adaptable<BulkRequest<String>, BulkRequest<TestIdentifiable<UUID>>, BulkResponseBody>
                    saveAllInputAdapters() {

                    return Adaptable.from(in -> in.map(name -> new TestIdentifiable<>(null, name)));
                }

                @Override
                public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> saveAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final BulkResponseBody out
            = adapter.saveAll(BulkRequest.of(List.of(NAME)), LIMITS, BulkReturnRepresentation.FULL);

        assertThat(out.successCount()).isEqualTo(1);
        assertThat(capturedRequest.get().items()).singleElement()
            .satisfies(entity -> assertThat(entity.name()).isEqualTo(NAME));
        assertThat(capturedLimits.get()).isSameAs(LIMITS);
    }
}
