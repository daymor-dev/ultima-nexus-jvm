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
import dev.daymor.ultimanexus.jvm.application.contract.patch.JsonPatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.port.input.bulk.InputPortPatchAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputAdapterPatchAll}: the wired input
 * port is called with the parsed patch documents, their
 * parallel-indexed target ids, and the supplied {@link BulkLimits},
 * and the resulting {@link BulkResult} is shaped into a
 * {@link BulkResponseBody} routed through the output pipeline.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputAdapterPatchAllTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per bulk request. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Sample model name on the target. */
    private static final String NAME = "Acme";

    @Test
    void shouldRunPatchAllThroughItsInputPort() {

        final UUID targetId = UUID.randomUUID();
        final Patch patch = MergePatch.empty();
        final AtomicReference<BulkRequest<Patch>> capturedRequest = new AtomicReference<>();
        final AtomicReference<List<UUID>> capturedIds = new AtomicReference<>();
        final AtomicReference<BulkLimits> capturedLimits = new AtomicReference<>();
        final BulkResult<TestIdentifiable<UUID>> portResult = BulkResult.of(
            List.of(BulkItemOutcome.success(0, null, BulkItemStatus.UPDATED, new TestIdentifiable<>(targetId, NAME))),
            null);
        final PatchApplier<TestIdentifiable<UUID>> applier = new NoOpApplier();
        final InputPortPatchAll<UUID, TestIdentifiable<UUID>> port = (request, ids, limits) -> {

            capturedRequest.set(request);
            capturedIds.set(ids);
            capturedLimits.set(limits);
            return portResult;
        };
        final InputAdapterPatchAll<UUID, UUID, TestIdentifiable<UUID>, BulkResponseBody> adapter
            = new InputAdapterPatchAll<>() {

                @Override
                public InputPortPatchAll<UUID, TestIdentifiable<UUID>> getInputPortPatchAll() {

                    return port;
                }

                @Override
                public PatchApplier<TestIdentifiable<UUID>> getPatchApplier() {

                    return applier;
                }

                @Override
                public Adaptable<BulkResponseBody, BulkResponseBody, BulkResponseBody> patchAllOutputAdapters() {

                    return Adaptable.identity();
                }
            };

        final BulkResponseBody out = adapter.patchAll(BulkRequest.of(List.of(patch)), List.of(targetId), LIMITS,
            BulkReturnRepresentation.FULL);

        assertThat(out.successCount()).isEqualTo(1);
        assertThat(capturedRequest.get().items()).containsExactly(patch);
        assertThat(capturedIds.get()).containsExactly(targetId);
        assertThat(capturedLimits.get()).isSameAs(LIMITS);
    }

    /** Identity {@link PatchApplier} used only to satisfy the adapter wiring. */
    private static final class NoOpApplier implements PatchApplier<TestIdentifiable<UUID>> {

        @Override
        public <P> TestIdentifiable<UUID> applyMergeDto(final TestIdentifiable<UUID> target, final P partial) {

            return target;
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
