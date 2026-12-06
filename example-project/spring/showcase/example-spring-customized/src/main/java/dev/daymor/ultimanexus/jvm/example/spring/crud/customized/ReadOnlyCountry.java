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

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Read-only reference data demonstrating
 * {@link GenerateStack#operations()} subset customization.
 *
 * <p>
 * Unlike {@link Company}, which generates the full six-operation
 * CRUD stack, {@code ReadOnlyCountry} opts into only
 * {@link CrudOperation#FIND_BY_ID} and
 * {@link CrudOperation#EXISTS_BY_ID}. The generated controller
 * therefore exposes only {@code GET /countries/{id}} and
 * {@code GET /countries/{id}/exists} — no POST/PUT/PATCH/DELETE.
 * </p>
 *
 * <p>
 * The {@link EntityConfig#tableName()} attribute also overrides
 * the auto-derived table name so the generated entity maps to
 * {@code ref_country} instead of the default {@code read_only_country}.
 * </p>
 *
 * {@snippet :
 *
 * ReadOnlyCountry country = ReadOnlyCountry.builder().code("US").name("United States").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  code The ISO 3166-1 alpha-2 country code.
 * @param  name The country name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(path = "/countries", operations = {
    CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
}, entity = @EntityConfig(tableName = "ref_country"))
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record ReadOnlyCountry(@Nullable UUID id, String code, String name) {}
