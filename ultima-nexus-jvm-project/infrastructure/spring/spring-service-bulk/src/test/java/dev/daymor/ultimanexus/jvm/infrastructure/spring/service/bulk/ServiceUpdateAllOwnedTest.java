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
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServiceUpdateAllOwnedTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** The shared-row writer's owner value. */
    private static final String ADMIN = "admin";

    @Test
    void shouldReplaceRowsWhenCallerOwnsEveryOne() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID first = table.add(OwnedRowsFixture.ALICE);
        final UUID second = table.add(OwnedRowsFixture.ALICE);

        final BulkResult<TestIdentifiable<UUID>> result = service(table).updateAll(
            BulkRequest.of(List.of(new TestIdentifiable<>(first, null), new TestIdentifiable<>(second, null))), LIMITS);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.UPDATED);
        assertThat(table.storedRows().values()).extracting(TestIdentifiable::name).containsOnly(OwnedRowsFixture.ALICE);
    }

    @Test
    void shouldReplaceNothingWhenOneRowBelongsToAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID foreign = table.add(OwnedRowsFixture.BOB);
        final Map<UUID, TestIdentifiable<UUID>> before = Map.copyOf(table.storedRows());
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest
            .of(List.of(new TestIdentifiable<>(mine, OwnedRowsFixture.ALICE), new TestIdentifiable<>(foreign, null)));

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service(table).updateAll(request, LIMITS));
        assertThat(table.storedRows()).isEqualTo(before);
    }

    @Test
    void shouldReplaceNothingWhenOneRowIsSharedAndCallerMayOnlyReadIt() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID shared = table.add(null);
        final Map<UUID, TestIdentifiable<UUID>> before = Map.copyOf(table.storedRows());
        final BulkRequest<TestIdentifiable<UUID>> request
            = BulkRequest.of(List.of(new TestIdentifiable<>(mine, null), new TestIdentifiable<>(shared, null)));

        assertThatExceptionOfType(NotFoundException.class).isThrownBy(() -> service(table).updateAll(request, LIMITS));
        assertThat(table.storedRows()).isEqualTo(before);
    }

    @Test
    void shouldReplaceNothingWhenOneItemNamesAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID other = table.add(OwnedRowsFixture.ALICE);
        final Map<UUID, TestIdentifiable<UUID>> before = Map.copyOf(table.storedRows());
        final BulkRequest<TestIdentifiable<UUID>> request = BulkRequest
            .of(List.of(new TestIdentifiable<>(mine, null), new TestIdentifiable<>(other, OwnedRowsFixture.BOB)));

        assertThatExceptionOfType(RowOwnershipViolationException.class)
            .isThrownBy(() -> service(table).updateAll(request, LIMITS));
        assertThat(table.storedRows()).isEqualTo(before);
    }

    @Test
    void shouldReplaceSharedRowWhenCallerMayWriteSharedRows() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndSharedWritable(ADMIN));
        final UUID shared = table.add(null);

        final BulkResult<TestIdentifiable<UUID>> result
            = service(table).updateAll(BulkRequest.of(List.of(new TestIdentifiable<>(shared, null))), LIMITS);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.UPDATED);
        assertThat(table.storedRows()).containsEntry(shared, new TestIdentifiable<>(shared, null));
    }

    private static ServiceUpdateAllOwned<UUID, TestIdentifiable<UUID>> service(final OwnedRowsFixture table) {

        final OutputPortUpdateById<UUID, TestIdentifiable<UUID>> update = (id, model) -> table.store(model);

        final class Service implements ServiceUpdateAllOwned<UUID, TestIdentifiable<UUID>>, OwnedFixtureService {

            @Override
            public OwnedRowsFixture table() {

                return table;
            }

            @Override
            public OutputPortUpdateById<UUID, TestIdentifiable<UUID>> getOutputPortUpdateById() {

                return update;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return new FakeBulkTransactionExecutor();
            }
        }

        return new Service();
    }
}
