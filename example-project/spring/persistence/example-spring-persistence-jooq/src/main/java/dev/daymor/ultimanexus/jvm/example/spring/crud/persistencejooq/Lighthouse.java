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

/**
 * A lighthouse showing that a link to a soft-deleting entity leaves the trash out on the jOOQ backend.
 *
 * <p>
 * The lighthouse itself hard-deletes, but its masts do not: {@link Mast} soft-deletes. A deleted mast keeps its row
 * and its place in the join table, yet it is no longer listed among the lighthouse's masts, counted with them, or read
 * back with the lighthouse -- exactly as the mast's own listing leaves it out. Restoring the mast puts it back.
 * </p>
 *
 * {@snippet :
 *
 * Lighthouse lighthouse = new Lighthouse(null, "north-point", Set.of(mast));
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The lighthouse name.
 * @param  masts The masts the lighthouse carries, stored in a join table.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@PersistJooq
@Queryable(filterable = true)
@GenerateMigration
@GenerateTests
public record Lighthouse(
    @Nullable UUID id, String name, @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Mast> masts){

}
