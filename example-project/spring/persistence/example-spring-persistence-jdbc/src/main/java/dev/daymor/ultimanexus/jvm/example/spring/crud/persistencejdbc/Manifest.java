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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.EntityConfig;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;

/**
 * Manifest entity showcasing optimistic locking on the Spring Data JDBC backend, with the entity as its own wire type.
 *
 * <p>
 * {@code versioned = true} maps Spring Data's {@code @Version} {@code version} column, so every read answers an
 * {@code ETag} validator derived from it, {@code If-None-Match} answers {@code 304 Not Modified} while the manifest
 * is unchanged, and an {@code If-Match} write against a stale version answers {@code 412 Precondition Failed}. With
 * {@code GenerateDtoMode.NONE} the domain type and the stored entity are one, so the generated suites for conditional
 * {@code PUT}, {@code PATCH} and {@code DELETE} run against it.
 * </p>
 *
 * {@snippet :
 *
 * Manifest manifest = new Manifest(null, "MAN-2026-001");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The manifest title.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack(entity = @EntityConfig(versioned = true))
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Manifest(@Nullable UUID id, String title) {

}
