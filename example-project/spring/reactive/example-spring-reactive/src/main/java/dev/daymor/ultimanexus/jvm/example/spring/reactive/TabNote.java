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
 * A note on a {@link BinderTab}: it reaches the versioned {@link Docket} two relationships away through a to-one chain
 * ({@code tab -> binder -> dockets}), and through a collection of binders.
 *
 * {@snippet :
 *
 * TabNote note = new TabNote(null, "Review", tab, Set.of());
 * }
 *
 * @param  id      The unique identifier.
 * @param  text    The note text.
 * @param  tab     The tab the note is on.
 * @param  binders The other binders the note refers to.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true)
public record TabNote(
    @Nullable UUID id, String text, @Relationship(type = RelationshipType.MANY_TO_ONE) @Nullable BinderTab tab,
    @Relationship(type = RelationshipType.MANY_TO_MANY, generate = RelationshipFeature.LINK)
    @Nullable Set<DocketBinder> binders) {}
