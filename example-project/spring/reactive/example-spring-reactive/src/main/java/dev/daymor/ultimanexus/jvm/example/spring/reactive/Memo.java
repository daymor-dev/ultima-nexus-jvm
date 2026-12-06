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
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.Searchable;

/**
 * A memo whose title is full-text searchable on the reactive stack.
 *
 * <p>
 * {@link Searchable} adds a generated {@code search_vector} column to the
 * memo's migration, and {@code @Queryable(filterable = true)} publishes the
 * {@code searchVectorMatches} filter on the generated WebFlux controller. The
 * R2DBC query executor resolves that filter with the same PostgreSQL
 * {@code tsvector} match as the blocking backends, so
 * {@code GET /api/memos?searchVectorMatches=rocket} answers only the memos
 * whose title matches, and {@code &sort=_searchRank,desc} puts the best match
 * first.
 * </p>
 *
 * {@snippet :
 *
 * Memo memo = new Memo(null, "rocket launch checklist");
 * }
 *
 * @param  id    The unique identifier.
 * @param  title The memo title, full-text searchable.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Queryable(filterable = true, count = true)
public record Memo(@Nullable UUID id, @Searchable String title) {}
