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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServiceSaveAllOwnedTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldStampCallerAsOwnerWhenItemsNameNone() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>> service = service(table);

        final BulkResult<TestIdentifiable<UUID>> result
            = service.saveAll(BulkRequest.of(List.of(item(null), item(null))), LIMITS);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.CREATED);
        assertThat(table.storedRows().values()).extracting(TestIdentifiable::name).containsOnly(OwnedRowsFixture.ALICE);
    }

    @Test
    void shouldStoreNothingWhenOneItemNamesAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>> service = service(table);
        final BulkRequest<TestIdentifiable<UUID>> request
            = BulkRequest.of(List.of(item(OwnedRowsFixture.ALICE), item(OwnedRowsFixture.BOB)));

        assertThatExceptionOfType(RowOwnershipViolationException.class)
            .isThrownBy(() -> service.saveAll(request, LIMITS));
        assertThat(table.storedRows()).isEmpty();
    }

    @Test
    void shouldKeepItemSharedWhenCallerMayWriteSharedRows() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndSharedWritable("admin"));
        final ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>> service = service(table);

        service.saveAll(BulkRequest.of(List.of(item(null))), LIMITS);

        assertThat(table.storedRows().values()).extracting(TestIdentifiable::name).containsOnlyNulls();
    }

    @Test
    void shouldStoreNothingWhenOneItemNamesSharedRowCallerMayOnlyRead() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID shared = table.add(null);
        final ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>> service = service(table);
        final BulkRequest<TestIdentifiable<UUID>> request
            = BulkRequest.of(List.of(item(OwnedRowsFixture.ALICE), new TestIdentifiable<>(shared, null)));

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service.saveAll(request, LIMITS));
        assertThat(table.storedRows()).containsExactlyEntriesOf(Map.of(shared, new TestIdentifiable<>(shared, null)));
    }

    private static TestIdentifiable<UUID> item(final @Nullable String owner) {

        return new TestIdentifiable<>(UUID.randomUUID(), owner);
    }

    private static ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>> service(final OwnedRowsFixture table) {

        final OutputPortSave<TestIdentifiable<UUID>> save = table::store;

        final class Service implements ServiceSaveAllOwned<UUID, TestIdentifiable<UUID>>, OwnedFixtureService {

            @Override
            public OwnedRowsFixture table() {

                return table;
            }

            @Override
            public OutputPortSave<TestIdentifiable<UUID>> getOutputPortSave() {

                return save;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return new FakeBulkTransactionExecutor();
            }
        }

        return new Service();
    }
}
