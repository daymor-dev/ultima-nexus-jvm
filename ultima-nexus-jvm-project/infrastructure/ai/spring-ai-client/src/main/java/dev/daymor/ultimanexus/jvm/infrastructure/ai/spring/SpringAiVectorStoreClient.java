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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.util.List;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort;

/**
 * {@link VectorStorePort} backed by Spring AI's {@link VectorStore}.
 *
 * <p>
 * Maps the neutral {@link VectorDocument} and {@link VectorQuery} carriers to
 * Spring AI's {@link Document} and {@link SearchRequest}, embedding documents
 * on {@code add} and running a similarity search on {@code search}. Any Spring
 * AI failure is translated into the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException} so no
 * Spring AI type leaks through the port.
 * </p>
 *
 * <p>
 * It holds shared documents only. A Spring AI store neither keeps one
 * tenant's documents apart from another's nor filters a search by the
 * framework's metadata conditions the same way on every backend, so a
 * document with a tenant, a search with a tenant or metadata conditions, and
 * a delete naming a tenant are refused with an
 * {@link IllegalArgumentException} rather than run unconfined.
 * </p>
 *
 * {@snippet :
 *
 * VectorStorePort port = new SpringAiVectorStoreClient(vectorStore);
 *
 * port.add(List.of(VectorDocument.of("doc-1", body)));
 * List<VectorDocument> hits = port.search(VectorQuery.of("billing question", 5));
 * }
 *
 * @author Malcolm Rozé
 * @see    VectorStorePort
 * @since  0.9.0
 */
public final class SpringAiVectorStoreClient implements VectorStorePort {

    /** The Spring AI vector store the documents are stored in and searched. */
    private final VectorStore vectorStore;

    /**
     * Creates a backend over the given vector store.
     *
     * @param store the vector store, never {@code null}.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The vector store is a Spring-managed shared singleton, not owned mutable state.")
    public SpringAiVectorStoreClient(final VectorStore store) {

        this.vectorStore = store;
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public void add(final List<VectorDocument> documents) {

        if (documents.stream().anyMatch(document -> document.tenant() != null)) {

            throw unconfined();
        }

        try {

            vectorStore.add(documents.stream().map(SpringAiVectorStoreClient::toDocument).toList());
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate("AI vector-store add failed", exception);
        }
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public List<VectorDocument> search(final VectorQuery query) {

        if (!MetadataFilter.none().equals(query.filter())) {

            throw unconfined();
        }

        try {

            final SearchRequest request = SearchRequest.builder()
                .query(query.text())
                .topK(query.topK())
                .similarityThreshold(query.similarityThreshold())
                .build();
            final List<Document> hits = vectorStore.similaritySearch(request);

            if (hits == null) {

                return List.of();
            }
            return hits.stream().map(SpringAiVectorStoreClient::toVectorDocument).toList();
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate("AI vector-store search failed", exception);
        }
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public void delete(final @Nullable String tenant, final List<String> ids) {

        if (tenant != null) {

            throw unconfined();
        }

        try {

            vectorStore.delete(ids);
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate("AI vector-store delete failed", exception);
        }
    }

    private static IllegalArgumentException unconfined() {

        return new IllegalArgumentException("The Spring AI vector store holds shared documents only: it cannot keep a "
            + "tenant's documents apart or filter a search by metadata. Store tenant-scoped or filtered documents in "
            + "the pgvector store (ultima-nexus.ai.pgvector.enabled=true)");
    }

    private static Document toDocument(final VectorDocument document) {

        final String id = document.id();

        if (id == null) {

            return new Document(document.text(), document.metadata());
        }
        return new Document(id, document.text(), document.metadata());
    }

    private static VectorDocument toVectorDocument(final Document document) {

        final String text = document.getText();
        final String safeText;

        if (text == null) {

            safeText = "";
        } else {

            safeText = text;
        }
        return new VectorDocument(document.getId(), safeText, document.getMetadata());
    }
}
