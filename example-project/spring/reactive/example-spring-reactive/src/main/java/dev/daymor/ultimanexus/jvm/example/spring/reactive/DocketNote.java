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
 * A note filed against one {@link Docket}: a to-one reference to a versioned entity.
 *
 * <p>
 * The docket inside a note is a read-only reference. A read answers it with its {@code version}; a write never
 * carries the docket's version or changes the docket row, which stays under its own endpoint and its own
 * {@code If-Match}.
 * </p>
 *
 * {@snippet :
 *
 * DocketNote note = new DocketNote(null, "Needs a signature", docket);
 * }
 *
 * @param  id     The unique identifier.
 * @param  text   The note text.
 * @param  docket The docket the note is filed against.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
public record DocketNote(
    @Nullable UUID id, String text,
    @Relationship(type = RelationshipType.MANY_TO_ONE, generate = RelationshipFeature.FIND) @Nullable Docket docket) {}
