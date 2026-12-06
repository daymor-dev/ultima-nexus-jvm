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
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * Mooring entity showcasing a Spring Data JDBC association to an aggregate with a generated split DTO.
 *
 * <p>
 * The store holds the dock as a typed id reference on the generated entity, while the generated model holds the dock
 * model. The generated entity mapper converts between the two by the dock's id.
 * </p>
 *
 * {@snippet :
 *
 * Mooring mooring = new Mooring(null, "mooring-1", null);
 * }
 *
 * @param  id   The unique identifier.
 * @param  name The mooring name, searchable.
 * @param  dock The dock the mooring belongs to, held as an id reference.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Mooring(
    @Nullable UUID id, @Searchable String name,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Dock dock) {

}
