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

package dev.daymor.ultimanexus.jvm.example.spring.crud.readgroup;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Bulk;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.annotation.Patch;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Catalog entity composing the read and write-shaping surface.
 *
 * <p>
 * A single entity carries {@link Queryable}, {@link Patch}, and {@link Bulk}
 * together, so its generated controller exposes dynamic filtering, partial
 * updates, and batch operations side by side — showing the read-shaping
 * features compose on one stack rather than each in isolation.
 * </p>
 *
 * {@snippet :
 *
 * Catalog catalog = new Catalog(null, "Spring catalog");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The catalog name (filterable, non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@Queryable(filterable = true, count = true, aggregate = true)
@Patch
@Bulk(operations = {
    BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL
}, filterRequiredPolicy = BulkSafety.OFF)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Catalog(@Nullable UUID id, @Filter(operators = {
    Operator.EQ, Operator.LIKE, Operator.STARTS_WITH
    }) @NotBlank String name){
}
