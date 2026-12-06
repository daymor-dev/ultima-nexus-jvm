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
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJdbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * Vessel entity showcasing how Spring Data JDBC models an association to
 * another aggregate.
 *
 * <p>
 * A vessel refers to the {@link Berth} it occupies, but the two are
 * separate aggregates: Spring Data JDBC deliberately does not load an
 * object graph across that boundary, so the generated entity holds the
 * berth as a typed id reference rather than a {@code Berth} field. Reading
 * the berth itself is a second, explicit query — which is the whole point
 * of the backend, and the difference from the JPA mapping of the same
 * shape.
 * </p>
 *
 * {@snippet :
 *
 * Vessel vessel = new Vessel(null, "MV Hokusai", null);
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The vessel name, searchable.
 * @param  berth The berth the vessel occupies, held as an id reference.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Vessel(
    @Nullable UUID id, @Searchable String name,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Berth berth) {

}
