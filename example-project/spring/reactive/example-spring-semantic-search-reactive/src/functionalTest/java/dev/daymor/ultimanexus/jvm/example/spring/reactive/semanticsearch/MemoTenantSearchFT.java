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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The semantic search over the tenant-scoped team memos end to end: real pgvector, the tenant bound from the verified
 * token, the embedding indexer storing each memo's vector under its tenant, and the search ranking, counting and
 * caching inside the caller's tenant only.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    ReactiveStack.WEB_APPLICATION_TYPE, "ultima-nexus.ai.embedding-indexer.sweep.interval=24h",
    "ultima-nexus.ai.embedding-indexer.sweep.initial-delay=24h"
})
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class MemoTenantSearchFT {

    /** The memos route. */
    private static final String MEMOS = "/api/memos";

    /** The memo search route. */
    private static final String SEARCH_ROUTE = MEMOS + "/semantic-search";

    /** The tenant that writes the memo. */
    private static final String ACME = "acme";

    /** Another tenant with memos of its own. */
    private static final String GLOBEX = "globex";

    /** A tenant that writes no memo, so any hit, score or count it sees would come from another tenant. */
    private static final String INITECH = "initech";

    /** The token claim naming the tenant. */
    private static final String TENANT_CLAIM = "tenant_id";

    /** The role every caller holds. */
    private static final String USER = "USER";

    /** The query asked. */
    private static final String RAIN = "rain";

    /** The body of a memo. */
    private static final String BODY = "{\"text\":\"%s\"}";

    /** Matches the id a written memo answers with. */
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    /** A memo of the first tenant. */
    private static final String ACME_RAIN = "rain again";

    /** A memo of the other tenant. */
    private static final String GLOBEX_RAIN = "rain for globex";

    /** The status of a token that names no tenant. */
    private static final int FORBIDDEN = 403;

    /** The longest wait for a memo to be embedded. */
    private static final Duration WAIT = Duration.ofSeconds(20);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the tokens each caller authenticates with. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Keeps the memos embedded. */
    @Autowired
    private EmbeddingIndexer indexer;

    /** Tells which memos have a vector, per tenant. */
    @Autowired
    private ReactiveVectorCatalogPort catalog;

    /** The fake embedding model. */
    @Autowired
    private KeywordEmbeddings embeddings;

    private WebTestClient clientOf(final String tenant) {

        return client(jwtTestFactory.mintForSubjectWithClaims(tenant + "-member", Map.of(TENANT_CLAIM, tenant), USER));
    }

    private WebTestClient client(final String token) {

        return WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port)
            .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .build();
    }

    private String writeAndIndex(final String tenant, final String text) {

        final byte[] body = clientOf(tenant).post()
            .uri(MEMOS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(BODY.formatted(text))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();
        final Matcher matcher = ID.matcher(new String(body, StandardCharsets.UTF_8));

        assertThat(matcher.find()).as("a written memo answers its identifier").isTrue();
        final String id = matcher.group(1);

        indexer.index(MemoEmbeddings.NAME, List.of(id))
            .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant))
            .block();
        await().atMost(WAIT)
            .until(() -> ReactorFlow.toMono(catalog.metadata(tenant, List.of(id))).block().containsKey(id));
        return id;
    }

    private String search(final String tenant, final String query) {

        return clientOf(tenant).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", query).build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    @Test
    void shouldNeverShowAnotherTenantsMemoItsScoreOrThatItExists() {

        final String id = writeAndIndex(ACME, "umbrella and rain on the roof");

        final String initech = search(INITECH, RAIN);

        assertThat(initech).contains("\"reason\":\"nothing_embedded\"")
            .doesNotContain(id)
            .doesNotContain("umbrella")
            .doesNotContain("\"score\"");
        assertThat(ReactorFlow.toMono(catalog.metadata(INITECH, List.of(id))).block()).isEmpty();
        assertThat(ReactorFlow.toMono(catalog.metadata(null, List.of(id))).block()).isEmpty();
    }

    @Test
    void shouldRankTheCallersOwnTenantsMemos() {

        final String id = writeAndIndex(ACME, "wet storm and rain all night");

        final String acme = search(ACME, "storm rain");

        assertThat(acme).contains("\"mode\":\"semantic\"").contains(id).contains("wet storm");
    }

    @Test
    void shouldEmbedTheSameQueryOncePerTenant() {

        writeAndIndex(ACME, ACME_RAIN);
        writeAndIndex(GLOBEX, GLOBEX_RAIN);
        final String query = "umbrella wet " + System.nanoTime();
        final int before = embeddings.embeddings();

        search(ACME, query);
        search(ACME, query);
        final String globex = search(GLOBEX, query);

        assertThat(embeddings.embeddings() - before).isEqualTo(2);
        assertThat(globex).contains(GLOBEX_RAIN).doesNotContain(ACME_RAIN);
    }

    @Test
    void shouldRefuseTokenThatNamesNoTenant() {

        client(jwtTestFactory.mintForSubject("nobody", USER)).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", RAIN).build())
            .exchange()
            .expectStatus()
            .isEqualTo(FORBIDDEN);
    }
}
