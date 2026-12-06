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

/**
 * Optional companion of {@link VectorStorePort} that stores documents whose
 * vectors were computed elsewhere, such as a batch embedded earlier or rows
 * moved from another table.
 *
 * <p>
 * The vectors must come from the embedding model the store is configured for;
 * the caller names that model and the store refuses any other, because
 * vectors of different models are not comparable.
 * </p>
 *
 * {@snippet :
 * PrecomputedVectorPort store = ...;
 * store.addEmbedded("my-embedding-model", List.of(new EmbeddedDocument(VectorDocument.of("doc-1", "text"), vector)));
 * }
 *
 * @author Malcolm Rozé
 * @see    EmbeddedDocument
 * @since  0.9.0
 */
public interface PrecomputedVectorPort {

    /**
     * Stores documents with their vectors, replacing a document with the same
     * id, in one transaction.
     *
     * @param  model             the embedding model that produced the
     *                           vectors, never {@code null}.
     * @param  documents         the documents and their vectors, never
     *                           {@code null}.
     * @throws AiClientException when the model is not the store's model, a
     *                           vector has the wrong dimension, or the store
     *                           call fails.
     */
    void addEmbedded(String model, List<EmbeddedDocument> documents);
}
