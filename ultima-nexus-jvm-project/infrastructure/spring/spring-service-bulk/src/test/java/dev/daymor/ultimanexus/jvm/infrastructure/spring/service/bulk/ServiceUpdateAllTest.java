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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.net.HttpURLConnection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceUpdateAllTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldReportEveryItemUpdatedWhenIdentified() {

        final OutputPortUpdateById<UUID, TestIdentifiable<UUID>> port = (id, model) -> model;
        final ServiceUpdateAll<UUID, TestIdentifiable<UUID>> service = serviceUpdating(port);
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest.of(
            List.of(new TestIdentifiable<>(UUID.randomUUID(), "a"), new TestIdentifiable<>(UUID.randomUUID(), "b")));

        final BulkResult<TestIdentifiable<UUID>> result = service.updateAll(request, LIMITS);

        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.UPDATED);
    }

    @Test
    void shouldFailItemWithoutIdentifier() {

        final OutputPortUpdateById<UUID, TestIdentifiable<UUID>> port = (id, model) -> model;
        final ServiceUpdateAll<UUID, TestIdentifiable<UUID>> service = serviceUpdating(port);
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest
            .of(List.of(new TestIdentifiable<>(UUID.randomUUID(), "ok"), new TestIdentifiable<>(null, "no-id")));

        final BulkResult<TestIdentifiable<UUID>> result = service.updateAll(request, LIMITS);

        assertThat(result.outcomes().get(0).status()).isEqualTo(BulkItemStatus.UPDATED);
        assertThat(result.outcomes().get(1).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(Objects.requireNonNull(result.outcomes().get(1).error()).status())
            .isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
    }

    private static ServiceUpdateAll<UUID, TestIdentifiable<UUID>> serviceUpdating(
        final OutputPortUpdateById<UUID, TestIdentifiable<UUID>> port) {

        final BulkTransactionExecutor executor = new FakeBulkTransactionExecutor();
        return new ServiceUpdateAll<>() {

            @Override
            public OutputPortUpdateById<UUID, TestIdentifiable<UUID>> getOutputPortUpdateById() {

                return port;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return executor;
            }
        };
    }
}
