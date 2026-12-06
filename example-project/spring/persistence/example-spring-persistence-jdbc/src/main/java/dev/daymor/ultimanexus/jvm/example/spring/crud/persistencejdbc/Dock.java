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

import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * Dock entity showcasing Spring Data JDBC with a generated split DTO.
 *
 * <p>
 * Unlike {@link Berth}, which is its own domain type, a dock has a generated model, request and response beside the
 * generated entity. {@link Mooring} refers to it across an aggregate boundary.
 * </p>
 *
 * {@snippet :
 *
 * Dock dock = new Dock(null, "pier-7");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The dock name, searchable.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Dock(@Nullable UUID id, @Searchable String name) {

}
