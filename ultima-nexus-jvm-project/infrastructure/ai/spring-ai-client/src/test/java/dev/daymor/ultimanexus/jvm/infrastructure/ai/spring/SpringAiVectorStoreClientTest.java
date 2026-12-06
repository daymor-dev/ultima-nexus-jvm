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
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link SpringAiVectorStoreClient} — mapping the neutral
 * carriers to Spring AI's {@link Document} / {@link SearchRequest} and back.
 *
 * @author Malcolm Rozé
 */
@ExtendWith(MockitoExtension.class)
class SpringAiVectorStoreClientTest {

    /** A reusable document text. */
    private static final String TEXT = "knowledge";

    /** A reusable document id. */
    private static final String DOC_ID = "doc-1";

    /** The requested number of hits. */
    private static final int TOP_K = 3;

    /** The requested similarity threshold. */
    private static final double THRESHOLD = 0.5;

    /** A tenant. */
    private static final String ACME = "acme";

    /** The mocked Spring AI vector store. */
    @Mock
    private VectorStore vectorStore;

    /** Captures the documents passed to the store on add. */
    @Captor
    private ArgumentCaptor<List<Document>> documentsCaptor;

    /** Captures the search request passed to the store on search. */
    @Captor
    private ArgumentCaptor<SearchRequest> requestCaptor;

    @Test
    void shouldMapDocumentWhenAdding() {

        final SpringAiVectorStoreClient client = new SpringAiVectorStoreClient(vectorStore);

        client.add(List.of(VectorDocument.of(DOC_ID, TEXT)));

        then(vectorStore).should().add(documentsCaptor.capture());
        assertThat(documentsCaptor.getValue()).singleElement().satisfies(document -> {

            assertThat(document.getId()).isEqualTo(DOC_ID);
            assertThat(document.getText()).isEqualTo(TEXT);
        });
    }

    @Test
    void shouldMapQueryAndHitsWhenSearching() {

        given(vectorStore.similaritySearch(requestCaptor.capture()))
            .willReturn(List.of(new Document("hit-1", TEXT, Map.of())));
        final SpringAiVectorStoreClient client = new SpringAiVectorStoreClient(vectorStore);

        final List<VectorDocument> hits = client.search(new VectorQuery(TEXT, TOP_K, THRESHOLD));

        assertThat(requestCaptor.getValue().getTopK()).isEqualTo(TOP_K);
        assertThat(requestCaptor.getValue().getSimilarityThreshold()).isEqualTo(THRESHOLD);
        assertThat(hits).singleElement().satisfies(hit -> assertThat(hit.text()).isEqualTo(TEXT));
    }

    @Test
    void shouldDeleteTheSharedDocumentsWhenNoTenantIsNamed() {

        final SpringAiVectorStoreClient client = new SpringAiVectorStoreClient(vectorStore);

        client.delete(null, List.of(DOC_ID));

        then(vectorStore).should().delete(List.of(DOC_ID));
    }

    @Test
    void shouldRefuseEveryTenantOrFilteredCallWhenTheStoreCannotConfineIt() {

        final SpringAiVectorStoreClient client = new SpringAiVectorStoreClient(vectorStore);
        final VectorQuery query = VectorQuery.of(TEXT, TOP_K);

        assertThatThrownBy(() -> client.add(List.of(new VectorDocument(DOC_ID, TEXT, Map.of(), ACME))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.search(query.withFilter(MetadataFilter.none().withTenant(ACME))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
            () -> client.search(query.withFilter(MetadataFilter.of(MetadataFilter.Condition.equalTo("owner", ACME)))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.delete(ACME, List.of(DOC_ID))).isInstanceOf(IllegalArgumentException.class);
        then(vectorStore).shouldHaveNoInteractions();
    }
}
