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

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServiceSaveAllTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Item name whose save the test helper rejects. */
    private static final String FAIL_MARKER = "fail";

    @Test
    void shouldReportEveryItemCreatedWhenSavesSucceed() {

        final ServiceSaveAll<UUID, TestIdentifiable<UUID>> service = serviceSaving(UnaryOperator.identity());
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest.of(
            List.of(new TestIdentifiable<>(UUID.randomUUID(), "a"), new TestIdentifiable<>(UUID.randomUUID(), "b")));

        final BulkResult<TestIdentifiable<UUID>> result = service.saveAll(request, LIMITS);

        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.failureCount()).isZero();
        assertThat(result.affectedRows()).isEqualTo(2);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.CREATED);
    }

    @Test
    void shouldIsolateFailingItemToOwnOutcome() {

        final ServiceSaveAll<UUID, TestIdentifiable<UUID>> service = serviceSaving(model -> {

            if (FAIL_MARKER.equals(model.name())) {

                throw new InvalidInputException("name rejected");
            }
            return model;
        });
        final BulkRequest<TestIdentifiable<UUID>> request
            = BulkRequest.of(List.of(new TestIdentifiable<>(UUID.randomUUID(), "ok"),
                new TestIdentifiable<>(UUID.randomUUID(), FAIL_MARKER)));

        final BulkResult<TestIdentifiable<UUID>> result = service.saveAll(request, LIMITS);

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failureCount()).isEqualTo(1);
        assertThat(result.outcomes().get(0).status()).isEqualTo(BulkItemStatus.CREATED);
        assertThat(result.outcomes().get(1).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(result.outcomes().get(1).error()).isNotNull();
    }

    @Test
    void shouldRejectRequestExceedingItemCap() {

        final ServiceSaveAll<UUID, TestIdentifiable<UUID>> service = serviceSaving(UnaryOperator.identity());
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest.of(List.of(new TestIdentifiable<>(null, "1"),
            new TestIdentifiable<>(null, "2"), new TestIdentifiable<>(null, "3"), new TestIdentifiable<>(null, "4"),
            new TestIdentifiable<>(null, "5"), new TestIdentifiable<>(null, "6")));

        assertThatExceptionOfType(InvalidInputException.class).isThrownBy(() -> service.saveAll(request, LIMITS));
    }

    private static ServiceSaveAll<UUID, TestIdentifiable<UUID>> serviceSaving(
        final UnaryOperator<TestIdentifiable<UUID>> saveBehaviour) {

        final OutputPortSave<TestIdentifiable<UUID>> port = saveBehaviour::apply;
        final BulkTransactionExecutor executor = new FakeBulkTransactionExecutor();
        return new ServiceSaveAll<>() {

            @Override
            public OutputPortSave<TestIdentifiable<UUID>> getOutputPortSave() {

                return port;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return executor;
            }
        };
    }
}
