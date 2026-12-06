/*
 * Copyright (C) 2026 daymor.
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

import jakarta.validation.constraints.NotBlank;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.Events;
import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;

/**
 * A tune whose genre the AI model fills in as soon as the tune is created, instead of at the next sweep.
 *
 * <p>
 * {@link Events} makes the generated service publish its created and updated events after commit, and the
 * {@code EnrichmentTrigger} declared by {@link TuneGenreTrigger} turns them into an enqueue of the tune for the
 * {@link TuneGenreSource}. A tune updated with its genre cleared is enriched again; a tune updated with its genre
 * kept is skipped.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/tunes {"title":"Jazz at dawn"} -> 201, and a moment later GET /api/tunes/{id} -> "genre":"jazz"
 * }
 *
 * @param  id    the unique identifier.
 * @param  title the title, the one field the model sees.
 * @param  genre the genre, filled by the enrichment; {@code null} until then.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.NONE)
@GenerateStack
@ExposeReactiveRest
@PersistR2dbc
@Events
public record Tune(@Nullable UUID id, @NotBlank String title, @Nullable String genre) {}
