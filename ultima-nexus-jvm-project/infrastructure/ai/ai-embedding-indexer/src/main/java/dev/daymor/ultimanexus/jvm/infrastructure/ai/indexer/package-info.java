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
 * The embedding indexer: keeps the vectors of a collection in step with its rows.
 *
 * <p>
 * A sweep scans the rows an {@link dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource} lists,
 * compares each row's version with the one stored beside its vector and queues the new, changed and missing rows in
 * bounded batches on the durable job queue; a batch job embeds them through the vector store. The vectors of rows that
 * are gone are removed, and the status counts only live rows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import org.jspecify.annotations.NullMarked;
