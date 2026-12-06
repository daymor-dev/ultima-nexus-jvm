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

/**
 * Hoist entity: an element of the collection Crane patches and filters through on the Spring Data JDBC persistence
 * backend.
 *
 * {@snippet :
 *
 * Hoist hoist = new Hoist(null, "hoist-1");
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The name the owning side's filters reach through the relationship.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Hoist(@Nullable UUID id, String name) {

}
