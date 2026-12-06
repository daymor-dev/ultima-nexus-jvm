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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.util.concurrent.Flow;

/**
 * Asks the embedding indexer to embed rows again, whatever their vector says.
 *
 * <p>
 * The explicit counterpart of the sweep, which embeds only rows whose vector is missing or stale: the answer states how
 * many rows and embedding requests were queued and what the quota left out, and a collection that is switched off
 * answers {@code PAUSED} and queues nothing. Authorise the caller before calling it: it spends embedding requests. It
 * queues batches and never calls the model itself.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<EmbeddingReprocessResult> result
 *     = embeddings.reprocess("tracks", EmbeddingReprocessRequest.ofIds(List.of("42")));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveEmbeddingReprocessPort {

    /**
     * Queues the rows of a collection to be embedded again.
     *
     * {@snippet :
     *
     * Flow.Publisher<EmbeddingReprocessResult> result
     *     = embeddings.reprocess("tracks", EmbeddingReprocessRequest.all(null));
     * }
     *
     * @param  collection the collection name.
     * @param  request    the rows to embed again.
     * @return            a publisher emitting what was queued, or signalling an {@link IllegalArgumentException} for an
     *                    unknown collection, an invalid identifier or too many identifiers.
     */
    Flow.Publisher<EmbeddingReprocessResult> reprocess(String collection, EmbeddingReprocessRequest request);
}
