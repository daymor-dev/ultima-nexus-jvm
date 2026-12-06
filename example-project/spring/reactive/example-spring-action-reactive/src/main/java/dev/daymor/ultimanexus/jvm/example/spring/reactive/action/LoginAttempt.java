/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Expires;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * A failed sign-in, kept for a day so an operator can look into a burst of them and then forgotten.
 *
 * <p>
 * {@code @Expires} turns the retention into a scheduled, cluster-locked, bounded batch delete on the reactive
 * stack: every hour the generated registrar hands the purge's publisher to the scheduling port, which subscribes to
 * it without blocking a thread and removes the attempts older than a day, oldest first, in batches. The
 * environment retunes the retention, the batch size and the cadence under
 * {@code ultima-nexus.schedule.tasks.login-attempt-expiry.*}.
 * </p>
 *
 * {@snippet :
 *
 * LoginAttempt attempt = new LoginAttempt(null, "203.0.113.7", Instant.now());
 * }
 *
 * @param  id          The attempt's identifier, assigned on insert.
 * @param  address     The address the attempt came from.
 * @param  attemptedAt When the attempt happened; indexed because the purge ranges over it.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistR2dbc
@Expires(field = "attemptedAt", after = "P1D", name = "login-attempt-expiry")
@GenerateTests
public record LoginAttempt(@Nullable UUID id, String address, @Indexed Instant attemptedAt) {}
