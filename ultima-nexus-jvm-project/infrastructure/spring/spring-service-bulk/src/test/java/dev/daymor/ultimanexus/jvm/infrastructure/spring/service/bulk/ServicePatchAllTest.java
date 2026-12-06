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
import java.util.Optional;
import java.util.UUID;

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
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class ServicePatchAllTest {

    /** Maximum items a bulk request may carry in these tests. */
    private static final int MAX_ITEMS = 5;

    /** Maximum rows a filtered write may affect in these tests. */
    private static final int MAX_AFFECTED = 100;

    /** Permissive limits with no filter/idempotency enforcement. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    @Test
    void shouldPatchEveryTargetThatExists() {

        final UUID idA = UUID.randomUUID();
        final UUID idB = UUID.randomUUID();
        final Map<UUID, TestIdentifiable<UUID>> store
            = Map.of(idA, new TestIdentifiable<>(idA, "old-a"), idB, new TestIdentifiable<>(idB, "old-b"));
        final ServicePatchAll<UUID, TestIdentifiable<UUID>> service = service(store);
        final BulkRequest<Patch> request
            = BulkRequest.of(List.of(MergeDtoPatch.of(new TestIdentifiable<>(idA, "new-a")),
                MergeDtoPatch.of(new TestIdentifiable<>(idB, "new-b"))));

        final BulkResult<TestIdentifiable<UUID>> result = service.patchAll(request, List.of(idA, idB), LIMITS);

        assertThat(result.successCount()).isEqualTo(2);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status).containsOnly(BulkItemStatus.UPDATED);
    }

    @Test
    void shouldFailMissingTargetWith404() {

        final UUID present = UUID.randomUUID();
        final UUID missing = UUID.randomUUID();
        final Map<UUID, TestIdentifiable<UUID>> store = Map.of(present, new TestIdentifiable<>(present, "x"));
        final ServicePatchAll<UUID, TestIdentifiable<UUID>> service = service(store);
        final BulkRequest<Patch> request
            = BulkRequest.of(List.of(MergeDtoPatch.of(new TestIdentifiable<>(present, "x2")),
                MergeDtoPatch.of(new TestIdentifiable<>(missing, "y"))));

        final BulkResult<TestIdentifiable<UUID>> result = service.patchAll(request, List.of(present, missing), LIMITS);

        assertThat(result.outcomes().get(0).status()).isEqualTo(BulkItemStatus.UPDATED);
        assertThat(result.outcomes().get(1).status()).isEqualTo(BulkItemStatus.FAILED);
        assertThat(Objects.requireNonNull(result.outcomes().get(1).error()).status())
            .isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
    }

    @Test
    void shouldRejectMismatchedTargetIdsSize() {

        final ServicePatchAll<UUID, TestIdentifiable<UUID>> service = service(Map.of());
        final BulkRequest<Patch> request = BulkRequest.of(List.of(MergeDtoPatch.of(new TestIdentifiable<>(null, "a"))));

        assertThatExceptionOfType(InvalidInputException.class)
            .isThrownBy(() -> service.patchAll(request, List.of(UUID.randomUUID(), UUID.randomUUID()), LIMITS))
            .withMessageContaining("parallel-indexed");
    }

    private static
        ServicePatchAll<UUID, TestIdentifiable<UUID>> service(final Map<UUID, TestIdentifiable<UUID>> store) {

        final OutputPortFindById<UUID, TestIdentifiable<UUID>> findById = id -> Optional.ofNullable(store.get(id));
        final OutputPortSave<TestIdentifiable<UUID>> save = model -> model;
        final PatchApplier<TestIdentifiable<UUID>> applier = new ReplacingPatchApplier();
        final BulkTransactionExecutor executor = new FakeBulkTransactionExecutor();

        return new ServicePatchAll<>() {

            @Override
            public OutputPortFindById<UUID, TestIdentifiable<UUID>> getOutputPortFindById() {

                return findById;
            }

            @Override
            public OutputPortSave<TestIdentifiable<UUID>> getOutputPortSave() {

                return save;
            }

            @Override
            public PatchApplier<TestIdentifiable<UUID>> getPatchApplier() {

                return applier;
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

                return executor;
            }
        };
    }

    /** Patch applier that returns the partial DTO verbatim — enough to exercise the dispatch + outcome flow. */
    private static final class ReplacingPatchApplier implements PatchApplier<TestIdentifiable<UUID>> {

        @Override
        public <P> TestIdentifiable<UUID> applyMergeDto(final TestIdentifiable<UUID> target, final P partial) {

            return new TestIdentifiable<>(target.id(), ((TestIdentifiable<?>) partial).name());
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
