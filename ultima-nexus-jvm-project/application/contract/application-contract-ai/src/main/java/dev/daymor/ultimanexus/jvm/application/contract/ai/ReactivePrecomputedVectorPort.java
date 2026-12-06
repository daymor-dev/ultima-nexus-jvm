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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.List;
import java.util.concurrent.Flow;

/**
 * Reactive peer of {@link PrecomputedVectorPort}.
 *
 * {@snippet :
 * ReactivePrecomputedVectorPort store = ...;
 * Flow.Publisher<Void> done = store.addEmbedded("my-embedding-model", rows);
 * }
 *
 * @author Malcolm Rozé
 * @see    EmbeddedDocument
 * @since  0.9.0
 */
public interface ReactivePrecomputedVectorPort {

    /**
     * Stores documents with their vectors, replacing a document with the same
     * id, in one transaction.
     *
     * @param  model     the embedding model that produced the vectors.
     * @param  documents the documents and their vectors.
     * @return           a publisher that completes when stored, signalling
     *                   {@link AiClientException} for a foreign model, a wrong
     *                   dimension or a store failure.
     */
    Flow.Publisher<Void> addEmbedded(String model, List<EmbeddedDocument> documents);
}
