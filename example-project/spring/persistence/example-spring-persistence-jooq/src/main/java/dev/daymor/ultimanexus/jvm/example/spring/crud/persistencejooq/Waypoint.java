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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejooq;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateMigration;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJooq;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * Waypoint entity showcasing the jOOQ persistence backend in isolation.
 *
 * <p>
 * {@link PersistJooq} makes the generator emit this entity's full CRUD
 * output adapter over jOOQ's type-safe DSL and generated {@code Tables.*}
 * instead of a JPA repository — proving the persistence port is
 * ORM-agnostic. jOOQ's code generator needs a build-time schema, which
 * {@link GenerateMigration} supplies as the generated migration; the
 * build runs the annotation processor once in its migrations phase to
 * emit that schema, feeds it to jOOQ codegen, then compiles the jOOQ
 * adapter against the generated tables. Nothing else in the app distracts
 * from the jOOQ backend.
 * </p>
 *
 * {@snippet :
 *
 * Waypoint waypoint = new Waypoint(null, "harbour-gate", region, Set.of(hazard));
 * }
 *
 * @param  id      The unique identifier.
 * @param  name    The waypoint name.
 * @param  region  The region this waypoint sits in, stored as a
 *                 foreign-key column.
 * @param  hazards The hazards this waypoint is tagged with, stored in a
 *                 join table.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@Queryable(filterable = true)
@GenerateMigration
@GenerateTests
public record Waypoint(
    @Nullable UUID id, @Searchable String name,
    @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable Region region,
    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Hazard> hazards){

}
