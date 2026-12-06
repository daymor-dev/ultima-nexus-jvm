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

package dev.daymor.ultimanexus.jvm.example.spring.crud.async;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Async;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Rollout entity showcasing asynchronous writes in isolation.
 *
 * <p>
 * {@link Async} makes the generated {@code RolloutController}'s save endpoint
 * return {@code 202 Accepted} with a poll URL instead of blocking, so a
 * long-running write completes on a background executor while the caller polls
 * for its result — with nothing else in the app to distract from the async
 * feature.
 * </p>
 *
 * {@snippet :
 *
 * Rollout rollout = new Rollout(null, "v1.2.0");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The rollout label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Async(AsyncOperation.SAVE)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Rollout(@Nullable UUID id, String label) {}
