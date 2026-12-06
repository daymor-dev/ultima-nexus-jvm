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

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceDeleteAllByIdTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldDeleteKnownIdsAndSkipUnknownOnes() {

        final UUID known = UUID.randomUUID();
        final UUID unknown = UUID.randomUUID();
        final Set<UUID> store = new HashSet<>(Set.of(known));
        final ServiceDeleteAllById<UUID, TestIdentifiable<UUID>> service = service(store);

        final BulkResult<UUID> result = service.deleteAllById(List.of(known, unknown), LIMITS);

        assertThat(result.outcomes().get(0).status()).isEqualTo(BulkItemStatus.DELETED);
        assertThat(result.outcomes().get(1).status()).isEqualTo(BulkItemStatus.SKIPPED);
        assertThat(result.affectedRows()).isEqualTo(1);
        assertThat(store).isEmpty();
    }

    private static ServiceDeleteAllById<UUID, TestIdentifiable<UUID>> service(final Set<UUID> store) {

        final OutputPortExistsById<UUID> existsById = store::contains;
        final OutputPortDeleteById<UUID> deleteById = store::remove;
        final BulkTransactionExecutor executor = new FakeBulkTransactionExecutor();

        return new ServiceDeleteAllById<>() {

            @Override
            public OutputPortExistsById<UUID> getOutputPortExistsById() {

                return existsById;
            }

            @Override
            public OutputPortDeleteById<UUID> getOutputPortDeleteById() {

                return deleteById;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return executor;
            }
        };
    }
}
