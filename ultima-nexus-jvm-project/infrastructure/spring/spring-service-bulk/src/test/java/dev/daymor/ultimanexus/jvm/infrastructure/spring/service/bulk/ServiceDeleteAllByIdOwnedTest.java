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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServiceDeleteAllByIdOwnedTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldDeleteRowsWhenCallerOwnsEveryOne() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID first = table.add(OwnedRowsFixture.ALICE);
        final UUID second = table.add(OwnedRowsFixture.ALICE);

        final BulkResult<UUID> result = service(table).deleteAllById(List.of(first, second), LIMITS);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.DELETED);
        assertThat(table.storedRows()).isEmpty();
    }

    @Test
    void shouldDeleteNothingWhenOneRowBelongsToAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID foreign = table.add(OwnedRowsFixture.BOB);
        final List<UUID> ids = List.of(mine, foreign);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service(table).deleteAllById(ids, LIMITS));
        assertThat(table.storedRows()).containsOnlyKeys(mine, foreign);
    }

    @Test
    void shouldRefuseUnknownIdentifierExactlyAsForeignOne() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final List<UUID> ids = List.of(mine, UUID.randomUUID());

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service(table).deleteAllById(ids, LIMITS));
        assertThat(table.storedRows()).containsOnlyKeys(mine);
    }

    @Test
    void shouldDeleteNothingWhenOneRowIsSharedAndCallerMayOnlyReadIt() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID shared = table.add(null);
        final List<UUID> ids = List.of(mine, shared);

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service(table).deleteAllById(ids, LIMITS));
        assertThat(table.storedRows()).containsOnlyKeys(mine, shared);
    }

    private static ServiceDeleteAllByIdOwned<UUID, TestIdentifiable<UUID>> service(final OwnedRowsFixture table) {

        final OutputPortExistsById<UUID> exists = id -> table.findById().findById(id).isPresent();
        final OutputPortDeleteById<UUID> delete = id -> table.storedRows().remove(id);

        final class Service implements ServiceDeleteAllByIdOwned<UUID, TestIdentifiable<UUID>>, OwnedFixtureService {

            @Override
            public OwnedRowsFixture table() {

                return table;
            }

            @Override
            public OutputPortExistsById<UUID> getOutputPortExistsById() {

                return exists;
            }

            @Override
            public OutputPortDeleteById<UUID> getOutputPortDeleteById() {

                return delete;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return new FakeBulkTransactionExecutor();
            }
        }

        return new Service();
    }
}
