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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.schedule;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Expires;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * A failed sign-in, kept for a day so an operator can look into a burst of them and then forgotten.
 *
 * <p>
 * {@code @Expires} turns the retention into a scheduled, cluster-locked, bounded batch delete: every hour the
 * generated registrar removes the attempts older than a day, oldest first, at most {@code batchSize * maxBatches}
 * rows per run. The environment retunes the retention, the batch size and the cadence under
 * {@code ultima-nexus.schedule.tasks.login-attempt-expiry.*}.
 * </p>
 *
 * @param id          The attempt's identifier, assigned on insert.
 * @param address     The address the attempt came from.
 * @param attemptedAt When the attempt happened; indexed because the purge ranges over it.
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Expires(field = "attemptedAt", after = "P1D", name = "login-attempt-expiry")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record LoginAttempt(@Nullable UUID id, String address, @Indexed Instant attemptedAt) {}
