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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencepolicy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistencePolicy;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Payment entity showcasing persistence resilience in isolation.
 *
 * <p>
 * {@link PersistencePolicy} wraps the generated {@code PaymentOutputPort} with
 * the {@code resilient} retry policy (configured in
 * {@code application.properties}), so a write is re-run on a deadlock or
 * connection failure the store rolls back — never on a partial-effect failure —
 * and {@code portMetrics = true} emits a per-attempt timing metric.
 * </p>
 *
 * {@snippet :
 *
 * Payment payment = new Payment(null, "PAY-001");
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The payment reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@PersistencePolicy(retry = "resilient", portMetrics = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Payment(@Nullable UUID id, String reference) {}
