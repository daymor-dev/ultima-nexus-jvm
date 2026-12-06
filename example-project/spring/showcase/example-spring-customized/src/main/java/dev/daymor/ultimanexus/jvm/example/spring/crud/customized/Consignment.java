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
import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record whose heavy bulk create is exposed asynchronously.
 *
 * <p>
 * {@link Bulk} exposes the body-driven {@code SAVE_ALL} endpoint
 * ({@code POST /consignments/bulk}), and {@link Async} flips
 * {@link AsyncOperation#SAVE_ALL} to the {@code 202 Accepted} + poll response
 * shape. The per-request preferences and effective limits are resolved on the
 * request thread; only the persist runs off it on the framework's managed
 * virtual-thread executor, and the shaped bulk response body becomes the job
 * result retrievable under {@code /async/jobs/{id}}.
 * </p>
 *
 * {@snippet :
 *
 * Consignment consignment = Consignment.builder().reference("CN-1001").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The consignment reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Bulk(operations = BulkOperation.SAVE_ALL)
@Async(AsyncOperation.SAVE_ALL)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Consignment(@Nullable UUID id, String reference) {}
