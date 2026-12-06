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

/**
 * A focused example of the semantic-search endpoint on the reactive stack.
 *
 * <p>
 * A note belongs to the account that wrote it. The framework's embedding indexer keeps each note's vector in the
 * pgvector store, under the note's identifier with the owner in its metadata, in step with the note
 * ({@link dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch.NoteEmbeddings});
 * {@code GET /api/notes/semantic-search} then ranks inside the signed-in caller's own notes only, and loads the
 * ranked notes through the generated, owner-scoped service.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import org.jspecify.annotations.NullMarked;
