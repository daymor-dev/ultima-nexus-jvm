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

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;

/**
 * Domain record persisted through the jOOQ output adapter whose schema is
 * sourced from a Liquibase changelog rather than a Flyway script.
 *
 * <p>
 * {@link PersistJooq} drives the jOOQ type-safe DSL over the
 * database-derived tables, while {@link GenerateMigration} renders this
 * entity's migration as a Liquibase changeset. The jOOQ code generator
 * consumes that changelog as its build-time schema source, so the
 * generated tables — and the adapter written against them — come from
 * Liquibase-formatted DDL just as readily as from a Flyway script. This
 * proves jOOQ code generation is migration-provider-agnostic, not wired
 * to Flyway alone. {@code Account} is the Flyway-backed counterpart.
 * </p>
 *
 * {@snippet :
 *
 * Landmark landmark = Landmark.builder().name("north-gate").build();
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The landmark name (non-nullable).
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeRest
@PersistJooq
@GenerateMigration(provider = GenerateMigration.Provider.LIQUIBASE)
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Landmark(@Nullable UUID id, String name) {}
