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

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.PurgeChildless;

/**
 * A sign-in, which lives for as long as a refresh token of it does and is forgotten once the last one is gone.
 *
 * <p>
 * {@code @PurgeChildless} turns that into a scheduled, cluster-locked, bounded batch delete declared on the parent
 * with the relationship: every hour the generated registrar removes the sign-ins that no {@link RefreshToken} points
 * at any more. A sign-in younger than the grace is left alone, because the token that keeps it alive is written just
 * after it; and a sign-in that gains a token between the purge choosing it and deleting it survives, because the
 * delete repeats the test in the same statement. The environment retunes the grace, the batch size and the cadence
 * under {@code ultima-nexus.schedule.tasks.sign-in-session-childless.*}.
 * </p>
 *
 * {@snippet :
 *
 * SignInSession session = new SignInSession(null, "ada", Instant.now());
 * }
 *
 * @param  id        The sign-in's identifier, assigned on insert.
 * @param  subject   Who signed in.
 * @param  createdAt When the sign-in was written; indexed because the purge ranges over it.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PurgeChildless(
    field = "createdAt",
    after = "PT1H",
    name = "sign-in-session-childless",
    children = @PurgeChildless.Child(type = RefreshToken.class, via = "session"))
public record SignInSession(@Nullable UUID id, String subject, @Indexed Instant createdAt) {}
