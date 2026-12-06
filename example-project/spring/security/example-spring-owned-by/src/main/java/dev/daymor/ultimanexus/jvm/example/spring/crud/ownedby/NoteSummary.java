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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby.persistence.NoteEntity;

/**
 * Read-only projection over {@link Note} exposing the note's identity and its text.
 *
 * <p>
 * Backs the endpoint pair {@code GET /notes/summaries} and {@code GET /notes/&#123;id&#125;/summary}. {@code Note} is
 * owned, so both answer only the caller's own rows and the shared ones: a note of another caller answers as an absent
 * one.
 * </p>
 *
 * {@snippet :
 *
 * NoteSummary summary = new NoteSummary(id, "Buy milk");
 * }
 *
 * @param  id   The note identifier.
 * @param  text The note body.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
public record NoteSummary(UUID id, String text) implements Projection<NoteEntity> {}
