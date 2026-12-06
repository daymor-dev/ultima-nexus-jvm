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
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * Pier entity: a to-one reference to a {@link Harbor} on the Spring Data JDBC persistence backend, filtered through the
 * related row and advertised as a HAL link.
 *
 * <p>
 * {@code @Filter(traversable = true)} lets a request filter Piers by the Harbor's own name
 * ({@code ?harborNameEq=...}); the store holds the reference as a key, so the generated adapter resolves the
 * related rows through Harbor's own output port, which keeps the tenant, ownership and soft-delete confinement
 * of the related rows in force.
 * </p>
 *
 * {@snippet :
 *
 * Pier pier = new Pier(null, "berth-1", harbor);
 * }
 *
 * @param  id     The unique identifier.
 * @param  label  The Pier's label.
 * @param  harbor The Harbor the Pier belongs to, stored as a key.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateStack
@PersistJdbc
@Queryable(filterable = true, hateoas = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Pier(
    @Nullable UUID id, String label, @Filter(traversable = true)
    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) @Nullable Harbor harbor) {

}
