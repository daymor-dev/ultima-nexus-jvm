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

import org.jspecify.annotations.Nullable;

/**
 * Outbound port the generated AI output adapter calls to add documents to and
 * search a vector store.
 *
 * <p>
 * The seam between the framework and whichever vector database is active. The
 * default implementation forwards to Spring AI's {@code VectorStore}, which
 * embeds each {@link VectorDocument} on {@link #add} and runs a similarity
 * search on {@link #search}. The generated adapter and the retrieval-augmented
 * completion path depend only on this vendor-neutral port, so the vector
 * backend (PGvector, Qdrant, an in-memory store, ...) is swappable without
 * regenerating.
 * </p>
 *
 * {@snippet :
 * VectorStorePort vectorStorePort = ...;
 * vectorStorePort.add(List.of(VectorDocument.of("doc-1", article.body())));
 * List<VectorDocument> hits = vectorStorePort.search(VectorQuery.of("billing question", 5));
 * }
 *
 * @author Malcolm Rozé
 * @see    VectorDocument
 * @see    VectorQuery
 * @since  0.9.0
 */
public interface VectorStorePort {

    /**
     * Adds documents to the vector store, embedding each one.
     *
     * @param  documents         the documents to add, never {@code null}.
     * @throws AiClientException when the call fails with a transport or
     *                           store-side error.
     */
    void add(List<VectorDocument> documents);

    /**
     * Searches the vector store for documents similar to the query.
     *
     * @param  query             the similarity query, never {@code null}.
     * @return                   the matching documents ordered by descending
     *                           similarity, never {@code null}, possibly
     *                           empty.
     * @throws AiClientException when the call fails with a transport or
     *                           store-side error.
     */
    List<VectorDocument> search(VectorQuery query);

    /**
     * Deletes one tenant's documents with the given ids; an id that is not
     * stored for that tenant is ignored, and another tenant's document with
     * the same id is left alone.
     *
     * {@snippet :
     *
     * vectorStorePort.delete("acme", List.of("doc-1"));
     * }
     *
     * @param  tenant            the tenant whose documents are deleted,
     *                           {@code null} for the shared documents.
     * @param  ids               the ids of the documents to delete, never
     *                           {@code null}.
     * @throws AiClientException when the call fails with a transport or
     *                           store-side error.
     */
    void delete(@Nullable String tenant, List<String> ids);
}
