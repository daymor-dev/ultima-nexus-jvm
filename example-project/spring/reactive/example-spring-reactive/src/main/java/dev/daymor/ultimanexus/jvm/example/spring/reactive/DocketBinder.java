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
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;

/**
 * A binder that gathers several {@link Docket}s: a to-many reference to a versioned entity.
 *
 * <p>
 * The dockets inside a binder are read-only references, each answered with its {@code version}. Writing the binder
 * never writes a docket row or its version.
 * </p>
 *
 * {@snippet :
 *
 * DocketBinder binder = new DocketBinder(null, "Q3", Set.of());
 * }
 *
 * @param  id      The unique identifier.
 * @param  name    The binder name.
 * @param  dockets The dockets the binder gathers.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
public record DocketBinder(
    @Nullable UUID id, String name, @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
        RelationshipFeature.LINK, RelationshipFeature.FIND
    }) @Nullable Set<Docket> dockets){
}
