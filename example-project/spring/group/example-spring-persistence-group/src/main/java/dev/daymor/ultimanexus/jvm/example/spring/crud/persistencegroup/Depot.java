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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencegroup;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;

/**
 * Depot entity persisted through jOOQ, alongside a JPA-backed entity.
 *
 * <p>
 * {@link PersistJooq} routes this entity's CRUD through the generated
 * jOOQ output adapter while the sibling {@code Parcel} uses JPA in the
 * same application, and {@link GenerateMigration} both emits its table's
 * schema and supplies the build-time schema jOOQ codegen needs. It shows
 * the jOOQ and JPA persistence backends coexisting behind the same
 * neutral output port, each with its own generated migration.
 * </p>
 *
 * {@snippet :
 *
 * Depot depot = new Depot(null, "north-hub");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The depot name.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@GenerateMigration
@GenerateTests
public record Depot(@Nullable UUID id, String name) {

}
