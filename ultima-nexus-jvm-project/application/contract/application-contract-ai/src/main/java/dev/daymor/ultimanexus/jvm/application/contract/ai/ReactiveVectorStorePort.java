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

import org.jspecify.annotations.Nullable;

/**
 * Reactive outbound port for a vector store, for a WebFlux application that
 * must not block the event loop on a similarity search.
 *
 * <p>
 * The reactive peer of {@link VectorStorePort}: each publisher completes (or,
 * for a search, emits its one list) when the store has answered, or signals an
 * {@link AiClientException} on a transport or store-side failure.
 * </p>
 *
 * {@snippet :
 * ReactiveVectorStorePort port = ...;
 * Flow.Publisher<Void> added = port.add(List.of(VectorDocument.of("doc-1", article.body())));
 * Flow.Publisher<List<VectorDocument>> hits = port.search(VectorQuery.of("billing question", 5));
 * }
 *
 * @author Malcolm Rozé
 * @see    VectorStorePort
 * @since  0.9.0
 */
public interface ReactiveVectorStorePort {

    /**
     * Adds documents to the vector store, embedding each one.
     *
     * @param  documents the documents to add, never {@code null}.
     * @return           a publisher completing once the documents are stored,
     *                   never {@code null}.
     */
    Flow.Publisher<Void> add(List<VectorDocument> documents);

    /**
     * Searches the vector store for documents similar to the query.
     *
     * @param  query the similarity query, never {@code null}.
     * @return       a publisher emitting the matching documents ordered by
     *               descending similarity, possibly empty, never
     *               {@code null}.
     */
    Flow.Publisher<List<VectorDocument>> search(VectorQuery query);

    /**
     * Deletes one tenant's documents with the given ids; an id that is not
     * stored for that tenant is ignored, and another tenant's document with
     * the same id is left alone.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> gone = port.delete("acme", List.of("doc-1"));
     * }
     *
     * @param  tenant the tenant whose documents are deleted, {@code null} for
     *                the shared documents.
     * @param  ids    the ids of the documents to delete, never {@code null}.
     * @return        a publisher completing once the documents are gone,
     *                never {@code null}.
     */
    Flow.Publisher<Void> delete(@Nullable String tenant, List<String> ids);
}
