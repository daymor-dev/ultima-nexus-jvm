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
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergeDtoPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServicePatchAllOwnedTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldPatchRowsWhenCallerOwnsEveryOne() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID first = table.add(OwnedRowsFixture.ALICE);
        final UUID second = table.add(OwnedRowsFixture.ALICE);

        final BulkResult<TestIdentifiable<UUID>> result = service(table)
            .patchAll(patches(OwnedRowsFixture.ALICE, OwnedRowsFixture.ALICE), List.of(first, second), LIMITS);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.UPDATED);
    }

    @Test
    void shouldPatchNothingWhenOneTargetBelongsToAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID mine = table.add(OwnedRowsFixture.ALICE);
        final UUID foreign = table.add(OwnedRowsFixture.BOB);
        final Map<UUID, TestIdentifiable<UUID>> before = Map.copyOf(table.storedRows());
        final BulkRequest<Patch> request = patches(OwnedRowsFixture.ALICE, OwnedRowsFixture.BOB);
        final List<UUID> targets = List.of(mine, foreign);

        assertThatExceptionOfType(NotFoundException.class)
            .isThrownBy(() -> service(table).patchAll(request, targets, LIMITS));
        assertThat(table.storedRows()).isEqualTo(before);
    }

    @Test
    void shouldPatchNothingWhenOneDocumentMovesRowToAnotherOwner() {

        final OwnedRowsFixture table = new OwnedRowsFixture(OwnershipScope.ownedAndShared(OwnedRowsFixture.ALICE));
        final UUID first = table.add(OwnedRowsFixture.ALICE);
        final UUID second = table.add(OwnedRowsFixture.ALICE);
        final Map<UUID, TestIdentifiable<UUID>> before = Map.copyOf(table.storedRows());
        final BulkRequest<Patch> request = patches(OwnedRowsFixture.ALICE, OwnedRowsFixture.BOB);
        final List<UUID> targets = List.of(first, second);

        assertThatExceptionOfType(RowOwnershipViolationException.class)
            .isThrownBy(() -> service(table).patchAll(request, targets, LIMITS));
        assertThat(table.storedRows()).isEqualTo(before);
    }

    private static BulkRequest<Patch> patches(final String firstOwner, final String secondOwner) {

        return BulkRequest.of(List.of(MergeDtoPatch.of(new TestIdentifiable<>(null, firstOwner)),
            MergeDtoPatch.of(new TestIdentifiable<>(null, secondOwner))));
    }

    private static ServicePatchAllOwned<UUID, TestIdentifiable<UUID>> service(final OwnedRowsFixture table) {

        final OutputPortSave<TestIdentifiable<UUID>> save = table::store;

        final class Service implements ServicePatchAllOwned<UUID, TestIdentifiable<UUID>>, OwnedFixtureService {

            @Override
            public OwnedRowsFixture table() {

                return table;
            }

            @Override
            public OutputPortFindById<UUID, TestIdentifiable<UUID>> getOutputPortFindById() {

                return table.findById();
            }

            @Override
            public OutputPortSave<TestIdentifiable<UUID>> getOutputPortSave() {

                return save;
            }

            @Override
            public PatchApplier<TestIdentifiable<UUID>> getPatchApplier() {

                return new OwnerReplacingPatchApplier();
            }

            @Override
            @SuppressWarnings({
                "unchecked", "rawtypes"
            })
            public Class<TestIdentifiable<UUID>> getModelClass() {

                return (Class) TestIdentifiable.class;
            }

            @Override
            public BulkTransactionExecutor getBulkTransactionExecutor() {

                return new FakeBulkTransactionExecutor();
            }
        }

        return new Service();
    }

    /** Applies a partial DTO's name — the fixture's owner — onto the target, as a patch touching the owner does. */
    private static final class OwnerReplacingPatchApplier implements PatchApplier<TestIdentifiable<UUID>> {

        @Override
        public <P> TestIdentifiable<UUID> applyMergeDto(final TestIdentifiable<UUID> target, final P partial) {

            final @Nullable String owner = ((TestIdentifiable<?>) partial).name();
            return new TestIdentifiable<>(target.id(), owner);
        }

        @Override
        public TestIdentifiable<UUID> applyMergePatch(final TestIdentifiable<UUID> target, final MergePatch patch) {

            return target;
        }

        @Override
        public TestIdentifiable<UUID> applyJsonPatch(final TestIdentifiable<UUID> target, final JsonPatch patch) {

            return target;
        }
    }
}
