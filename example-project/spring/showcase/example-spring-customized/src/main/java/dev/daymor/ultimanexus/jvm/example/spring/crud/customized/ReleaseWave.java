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

import dev.daymor.ultimanexus.jvm.annotation.Async;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose heavy create is exposed asynchronously.
 *
 * <p>
 * {@link Async} flips {@link AsyncOperation#SAVE} to the
 * {@code 202 Accepted} + poll response shape: a {@code POST /release-waves}
 * returns immediately with a {@code Location} pointing at a job resource
 * under {@code /async/jobs/{id}}, and the persist runs off the request
 * thread on the framework's managed virtual-thread executor. Every other
 * operation stays synchronous — only the listed operation becomes
 * asynchronous, which is why the rest of the generated stack is unchanged.
 * </p>
 *
 * {@snippet :
 *
 * ReleaseWave releaseWave = ReleaseWave.builder().label("nightly-batch").build();
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The releaseWave label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Async(AsyncOperation.SAVE)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record ReleaseWave(@Nullable UUID id, String label) {}
