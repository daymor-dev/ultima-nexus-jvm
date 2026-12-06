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

import java.util.Set;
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
 * Crane entity: a many-to-many collection of {@link Hoist} rows replaced by a patch and filtered through on the Spring
 * Data JDBC persistence backend.
 *
 * <p>
 * {@code patchable = true} lets a {@code PATCH} replace the whole set from the ids it names, and
 * {@code @Filter(traversable = true)} lets a request filter Cranes by a Hoist's own name
 * ({@code ?hoistsNameEq=...}). The relationship lives in a join table, so the store resolves both through the
 * Hoist's own output port and the join rows instead of a join the store does not have.
 * </p>
 *
 * {@snippet :
 *
 * Crane crane = new Crane(null, "crane-1", Set.of(hoist));
 * }
 *
 * @param  id     The unique identifier.
 * @param  label  The Crane's label.
 * @param  hoists The Hoists attached to the Crane, stored in a join table.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateStack
@PersistJdbc
@Queryable(filterable = true)
@GenerateMigration
@ExposeRest
@GenerateTests
public record Crane(
    @Nullable UUID id, String label,
    @Filter(traversable = true) @Relationship(type = RelationshipType.MANY_TO_MANY, patchable = true, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Hoist> hoists){

}
