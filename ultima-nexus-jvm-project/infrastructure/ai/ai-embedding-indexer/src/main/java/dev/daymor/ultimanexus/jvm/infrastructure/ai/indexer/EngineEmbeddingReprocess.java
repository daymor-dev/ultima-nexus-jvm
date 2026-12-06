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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.Objects;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.ReactiveEmbeddingReprocessPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The {@link ReactiveEmbeddingReprocessPort} application code calls, served by the indexer.
 *
 * {@snippet :
 *
 * ReactiveEmbeddingReprocessPort reprocess = new EngineEmbeddingReprocess(indexer);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EngineEmbeddingReprocess implements ReactiveEmbeddingReprocessPort {

    /** The indexer that queues the rows. */
    private final EmbeddingIndexer indexer;

    /**
     * Creates the port.
     *
     * @param embeddingIndexer the indexer.
     */
    public EngineEmbeddingReprocess(final EmbeddingIndexer embeddingIndexer) {

        this.indexer = Objects.requireNonNull(embeddingIndexer, "indexer");
    }

    @Override
    public Flow.Publisher<EmbeddingReprocessResult> reprocess(
        final String collection, final EmbeddingReprocessRequest request) {

        return ReactorFlow.toFlow(indexer.reprocess(collection, request));
    }
}
