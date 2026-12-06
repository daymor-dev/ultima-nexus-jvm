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

package dev.daymor.ultimanexus.jvm.application.port.input.bulk;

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
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the body-driven bulk input port interfaces are usable
 * — a hand-written implementation of each compiles and its
 * method returns the supplied {@link BulkResult}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkInputPortContractTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per filtered write. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldExposeBulkSaveAllContract() {

        final InputPortSaveAll<UUID, TestIdentifiable<UUID>> port = (request, limits) -> BulkResult.of(List.of(), null);

        assertThat(port.saveAll(BulkRequest.of(List.of(new TestIdentifiable<>(null, "a"))), LIMITS).allSucceeded())
            .isTrue();
    }

    @Test
    void shouldExposeBulkUpdateAllContract() {

        final InputPortUpdateAll<UUID, TestIdentifiable<UUID>> port
            = (request, limits) -> BulkResult.of(List.of(), null);

        assertThat(
            port.updateAll(BulkRequest.of(List.of(new TestIdentifiable<>(UUID.randomUUID(), "a"))), LIMITS).outcomes())
            .isEmpty();
    }

    @Test
    void shouldExposeBulkPatchAllContract() {

        final InputPortPatchAll<UUID, TestIdentifiable<UUID>> port
            = (request, targetIds, limits) -> BulkResult.of(List.of(), null);
        final Patch patch = MergePatch.empty();

        assertThat(port.patchAll(BulkRequest.of(List.of(patch)), List.of(UUID.randomUUID()), LIMITS).failureCount())
            .isZero();
    }

    @Test
    void shouldExposeBulkDeleteAllByIdContract() {

        final InputPortDeleteAllById<UUID> port = (ids, limits) -> BulkResult.of(List.of(), null);

        assertThat(port.deleteAllById(List.of(UUID.randomUUID()), LIMITS).successCount()).isZero();
    }

    @Test
    void shouldReportTheSuppliedOutcomeStatuses() {

        final InputPortDeleteAllById<UUID> port = (ids, limits) -> BulkResult
            .of(List.of(BulkItemOutcome.success(0, null, BulkItemStatus.DELETED, ids.get(0))), null);

        final UUID id = UUID.randomUUID();
        final BulkResult<UUID> result = port.deleteAllById(List.of(id), LIMITS);

        assertThat(result.outcomes()).singleElement().satisfies(outcome -> {

            assertThat(outcome.status()).isEqualTo(BulkItemStatus.DELETED);
            assertThat(outcome.item()).isEqualTo(id);
        });
    }
}
