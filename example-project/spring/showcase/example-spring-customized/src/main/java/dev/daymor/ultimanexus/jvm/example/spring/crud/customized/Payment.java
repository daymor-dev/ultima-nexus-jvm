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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistencePolicy;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Payment record whose persistence path is hardened with framework-managed
 * behaviors, the showcase for {@link PersistencePolicy}.
 *
 * <p>
 * {@code @PersistencePolicy(retry = "resilient", portMetrics = true)} wraps the
 * generated {@code PaymentOutputPort} bean with two behaviors without touching the
 * use case: a transient-failure retry whose attempt count and backoff are the
 * {@code resilient} policy's values under
 * {@code ultima-nexus.persistence.retry.resilient.*}, and a port-boundary timer
 * that records each store round-trip distinctly from the use-case timing. The
 * annotation names the policy and opts in; the operator tunes the numbers per
 * environment. Persistence stays the default JPA output, so the behaviors decorate
 * a real database round-trip.
 * </p>
 *
 * {@snippet :
 *
 * Payment payment = Payment.builder().reference("PAY-1").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The human-facing payment reference.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateStack
@PersistencePolicy(retry = "resilient", portMetrics = true)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Payment(@Nullable UUID id, String reference) {}
