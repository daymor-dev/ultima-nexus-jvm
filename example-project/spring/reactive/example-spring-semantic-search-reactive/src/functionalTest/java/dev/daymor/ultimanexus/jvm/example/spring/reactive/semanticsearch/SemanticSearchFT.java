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
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The semantic-search endpoint end to end: real pgvector, the generated owner-scoped notes, signed tokens, and a fake
 * embedding model that counts its calls.
 *
 * <p>
 * Each test signs in as subjects of its own, so the notes of one test never answer another's search.
 * </p>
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
class SemanticSearchFT {

    /** The tenant every caller signs in to; the notes are shared by every tenant. */
    private static final Map<String, Object> TENANT = Map.of("tenant_id", "acme");

    /** The notes collection. */
    private static final String NOTES = "/api/notes";

    /** The search route. */
    private static final String SEARCH_ROUTE = "/api/notes/semantic-search";

    /** The base URL of the running server, before the port. */
    private static final String LOCALHOST = "http://localhost:";

    /** A note about rain. */
    private static final String UMBRELLA = "umbrella and rain tonight";

    /** The query for rain. */
    private static final String RAIN = "rain";

    /** A note about the sun. */
    private static final String SUNNY = "sunny beach and warm sun";

    /** A note about music. */
    private static final String GUITAR = "guitar songs by the beach";

    /** The role every caller holds, so only ownership separates them. */
    private static final String USER = "USER";

    /** The body of a note. */
    private static final String BODY = "{\"text\":\"%s\"}";

    /** Matches the id a created row answers with. */
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    /** The query-length limit of the example. */
    private static final int MAX_QUERY = 300;

    /** The status of a refused query. */
    private static final int BAD_REQUEST = 400;

    /** The status of a spent quota. */
    private static final int TOO_MANY = 429;

    /** The status of an unavailable AI. */
    private static final int UNAVAILABLE = 503;

    /** Seconds until the quota refills. */
    private static final int RESUME_IN = 90;

    /** The longest wait for a note to be embedded. */
    private static final Duration WAIT = Duration.ofSeconds(20);

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the tokens each caller authenticates with. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Keeps the notes embedded. */
    @Autowired
    private EmbeddingIndexer indexer;

    /** Tells which notes have a vector. */
    @Autowired
    private ReactiveVectorCatalogPort catalog;

    /** The fake embedding model. */
    @Autowired
    private KeywordEmbeddings embeddings;

    @AfterEach
    void recoverTheModel() {

        embeddings.failWith(null);
    }

    private WebTestClient clientFor(final String subject) {

        return WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .defaultHeader(HttpHeaders.AUTHORIZATION,
                "Bearer " + jwtTestFactory.mintForSubjectWithClaims(subject, TENANT, USER))
            .build();
    }

    private static String subject(final String name) {

        return name + "-" + UUID.randomUUID();
    }

    private void writeAndIndex(final String owner, final String text) {

        final byte[] body = clientFor(owner).post()
            .uri(NOTES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(BODY.formatted(text))
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();
        final Matcher matcher = ID.matcher(new String(body, StandardCharsets.UTF_8));

        assertThat(matcher.find()).as("a created note answers its identifier").isTrue();
        final String id = matcher.group(1);

        indexer.index(NoteEmbeddings.NAME, List.of(id)).block();
        await().atMost(WAIT)
            .until(() -> ReactorFlow.toMono(catalog.metadata(null, List.of(id))).block().containsKey(id));
    }

    private String search(final String caller, final String query) {

        return clientFor(caller).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", query).build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    @Test
    void shouldRankOnlyTheCallersOwnNotesWhenAnotherCallersNoteIsCloser() {

        final String alice = subject("alice");
        final String bob = subject("bob");
        writeAndIndex(alice, "pasta recipe for dinner");
        writeAndIndex(alice, UMBRELLA);
        writeAndIndex(bob, "rain rain storm and wet umbrella");

        final String answer = search(alice, RAIN);

        assertThat(answer).contains("\"mode\":\"semantic\"").contains(UMBRELLA).doesNotContain("storm");
        assertThat(answer.indexOf(UMBRELLA)).isLessThan(answer.indexOf("pasta recipe"));
    }

    @Test
    void shouldEmbedQueryOnceWhenTwoCallersAskItWithDifferentSpacing() {

        final String carol = subject("carol");
        final String dave = subject("dave");
        writeAndIndex(carol, SUNNY);
        writeAndIndex(dave, GUITAR);
        final int before = embeddings.embeddings();

        search(carol, "beach sun");
        final String second = search(dave, "  BEACH   Sun ");

        assertThat(embeddings.embeddings() - before).isEqualTo(1);
        assertThat(second).contains(GUITAR).doesNotContain(SUNNY);
    }

    @Test
    void shouldSayNothingIsEmbeddedWhenTheCallerHasNoIndexedNote() {

        final String answer = search(subject("erin"), "music");

        assertThat(answer).contains("\"mode\":\"unavailable\"").contains("\"reason\":\"nothing_embedded\"");
    }

    @Test
    void shouldRejectQueryOverTheLimitWithTypedProblemAndEmbedNothing() {

        final int before = embeddings.embeddings();

        final String problem = clientFor(subject("frank")).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", "x".repeat(MAX_QUERY + 1)).build())
            .exchange()
            .expectStatus()
            .isEqualTo(BAD_REQUEST)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(problem).contains("\"code\":\"query_too_long\"").contains("\"maxLength\":" + MAX_QUERY);
        assertThat(embeddings.embeddings()).isEqualTo(before);
    }

    @Test
    void shouldRefuseAnonymousCaller() {

        WebTestClient.bindToServer()
            .baseUrl(LOCALHOST + port)
            .build()
            .get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", RAIN).build())
            .exchange()
            .expectStatus()
            .isUnauthorized();
    }

    @Test
    void shouldAnswerUnavailableWhenTheModelIsDown() {

        final String gina = subject("gina");
        writeAndIndex(gina, "rain on the window");
        embeddings.failWith(new AiUnavailable("no embedding model configured"));

        final String answer = clientFor(gina).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", "never asked " + UUID.randomUUID()).build())
            .exchange()
            .expectStatus()
            .isEqualTo(UNAVAILABLE)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(answer).contains("\"reason\":\"ai_unavailable\"");
    }

    @Test
    void shouldAnswerUnavailableWithTheProviderCodeWhenTheProviderIsOverloaded() {

        final String ivan = subject("ivan");
        writeAndIndex(ivan, "snow on the roof");
        embeddings.failWith(AiClientException.of("embedding failed", UNAVAILABLE, null,
            new IllegalStateException("503 . This model is currently experiencing high demand.")));

        final String answer = clientFor(ivan).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", "outage " + UUID.randomUUID()).build())
            .exchange()
            .expectStatus()
            .isEqualTo(UNAVAILABLE)
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();

        assertThat(answer).contains("\"reason\":\"ai_provider_unavailable\"").doesNotContain("high demand");
    }

    @Test
    void shouldAnswerTooManyRequestsWithRetryAfterWhenTheQuotaIsSpent() {

        final String hugo = subject("hugo");
        writeAndIndex(hugo, "sun and warm beach");
        embeddings.failWith(new QuotaExhausted("rpd", Instant.now().plusSeconds(RESUME_IN)));

        final String retryAfter = clientFor(hugo).get()
            .uri(builder -> builder.path(SEARCH_ROUTE).queryParam("q", "quota " + UUID.randomUUID()).build())
            .exchange()
            .expectStatus()
            .isEqualTo(TOO_MANY)
            .returnResult(String.class)
            .getResponseHeaders()
            .getFirst(HttpHeaders.RETRY_AFTER);

        assertThat(Long.parseLong(retryAfter)).isBetween(1L, (long) RESUME_IN);
    }
}
