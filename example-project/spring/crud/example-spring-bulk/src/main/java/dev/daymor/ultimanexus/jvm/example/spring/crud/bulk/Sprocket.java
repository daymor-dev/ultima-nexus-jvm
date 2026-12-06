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

package dev.daymor.ultimanexus.jvm.example.spring.crud.bulk;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Sprocket entity showcasing batch operations in isolation.
 *
 * <p>
 * {@link Bulk} weaves a batch {@code SAVE_ALL} endpoint into the generated
 * {@code SprocketController} that persists many records in one request, with
 * nothing else in the app to distract from the bulk feature.
 * </p>
 *
 * <p>
 * Every item is validated like a single create before anything is stored: a
 * batch whose second item has a blank {@code label} answers
 * {@code 400 Bad Request} naming {@code items[1].label}, and none of the
 * batch's items is saved.
 * </p>
 *
 * {@snippet :
 *
 * Sprocket sprocket = new Sprocket(null, "SPR-1");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The sprocket label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Bulk(operations = BulkOperation.SAVE_ALL, filterRequiredPolicy = BulkSafety.OFF)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Sprocket(@Nullable UUID id, @NotBlank String label) {}
