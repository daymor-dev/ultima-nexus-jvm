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
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Gear entity showing filtered bulk writes that refuse to run without a filter.
 *
 * <p>
 * The filtered update and patch are exposed, and {@code filterRequiredPolicy = ENFORCE} makes a request that
 * names no filter a {@code 422 Unprocessable Content} rather than a write to every row. The policy governs only
 * the writes whose rows a filter chooses; a body-driven batch such as {@code SAVE_ALL} writes exactly what it was
 * sent and would be unaffected by it.
 * </p>
 *
 * {@snippet :
 *
 * Gear gear = new Gear(null, "GR-12");
 * }
 *
 * @param  id    The unique identifier.
 * @param  label The gear label (non-nullable).
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@Queryable(filterable = true)
@Bulk(operations = {
    BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED
}, filterRequiredPolicy = BulkSafety.ENFORCE)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Gear(@Nullable UUID id, @NotBlank String label) {}
