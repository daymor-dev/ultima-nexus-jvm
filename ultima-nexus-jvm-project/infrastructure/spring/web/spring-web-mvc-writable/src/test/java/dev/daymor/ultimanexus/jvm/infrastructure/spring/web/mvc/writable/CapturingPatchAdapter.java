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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterPatchById;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.PatchApplier;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortApplyPatchById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

/**
 * Test-only stub adapter that captures the {@link Patch} forwarded
 * by the controller under test and returns a fixed empty
 * {@link ResponseEntity}. The accessor methods that surround the
 * default {@code patchById(I, Patch)} are never invoked because
 * the test exercises the short-circuit override.
 *
 * <p>
 * Living in its own compilation unit keeps the SPI imports out of
 * the controller test class, lowering its
 * {@code PMD.CouplingBetweenObjects} count to a healthy level.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CapturingPatchAdapter
    implements InputAdapterPatchById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> {

    /** Slot capturing the patch forwarded by the controller. */
    private final AtomicReference<@Nullable Patch> received;

    CapturingPatchAdapter(final AtomicReference<@Nullable Patch> received) {

        this.received = received;
    }

    @Override
    public InputPortApplyPatchById<Integer, TestIdentifiable<Integer>> getInputPortApplyPatchById() {

        return null;
    }

    @Override
    public PatchApplier<TestIdentifiable<Integer>> getPatchApplier() {

        return null;
    }

    @Override
    public Adaptable<Integer, Integer, ResponseEntity<?>> patchByIdInputAdapters() {

        return null;
    }

    @Override
    public Adaptable<TestIdentifiable<Integer>, ResponseEntity<?>, ResponseEntity<?>> patchByIdOutputAdapters() {

        return null;
    }

    @Override
    public ResponseEntity<?> patchById(final Integer id, final Patch object) {

        received.set(object);
        return ResponseEntity.ok().build();
    }

    @Override
    public ResponseEntity<?> patchById(
        final Integer id, final Patch object, final Predicate<VersionSnapshot> precondition) {

        received.set(object);
        return ResponseEntity.ok().build();
    }
}
