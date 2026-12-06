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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.Filter;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * Derrick entity: a many-to-many collection of {@link Winch} rows replaced by a patch and filtered through on the
 * Spring Data R2DBC persistence backend.
 *
 * <p>
 * {@code patchable = true} lets a {@code PATCH} replace the whole set from the ids it names, and
 * {@code @Filter(traversable = true)} lets a request filter Derricks by a Winch's own name
 * ({@code ?winchesNameEq=...}). The relationship lives in a join table, so the store resolves both through the
 * Winch's own output port and the join rows instead of a join the store does not have.
 * </p>
 *
 * {@snippet :
 *
 * Derrick derrick = new Derrick(null, "crane-1", Set.of(winche));
 * }
 *
 * @param  id      The unique identifier.
 * @param  label   The Derrick's label.
 * @param  winches The Winchs attached to the Derrick, stored in a join table.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateStack
@PersistR2dbc
@Queryable(filterable = true)
@ExposeReactiveRest
@GenerateTests
public record Derrick(
    @Nullable UUID id, String label,
    @Filter(traversable = true) @Relationship(type = RelationshipType.MANY_TO_MANY, patchable = true, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Winch> winches){

}
