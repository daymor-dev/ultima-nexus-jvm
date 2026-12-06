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
 * Domain record persisted through the jOOQ output adapter instead of JPA.
 *
 * <p>
 * {@link PersistJooq} fulfils the same transport- and storage-neutral
 * output ports a {@link ExposeRest} REST surface drives, but with a
 * generated adapter written against jOOQ's type-safe DSL over the
 * database-derived tables rather than a Spring Data repository. The
 * generated migration is the schema source the jOOQ code generator
 * consumes at build time, so the same annotated record drives the table,
 * the migration, and the type-safe DSL — proving the framework's
 * persistence ports are not JPA-shaped.
 * </p>
 *
 * {@snippet :
 *
 * Account account = Account.builder().reference("ACC-001").build();
 * }
 *
 * @param  id        The unique identifier.
 * @param  reference The account reference (non-nullable).
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeRest
@PersistJooq
@GenerateMigration(version = "900")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Account(@Nullable UUID id, String reference) {}
