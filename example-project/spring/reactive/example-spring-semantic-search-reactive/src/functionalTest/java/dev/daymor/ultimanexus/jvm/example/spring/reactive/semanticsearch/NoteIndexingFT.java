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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexStatus;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * The embedding indexer end to end: notes written through the generated REST surface, the run-now and status routes
 * of the operator, the real R2DBC job queue and pgvector store, and a fake embedding model.
 *
 * <p>
 * Every test starts from a collection whose live notes are all embedded, so the counts it reads are its own.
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
class NoteIndexingFT {

    /** The notes collection. */
    private static final String NOTES = "/api/notes";

    /** The tenant every caller signs in to; the notes are shared by every tenant. */
    private static final Map<String, Object> TENANT = Map.of("tenant_id", "acme");

    /** The operator routes of the indexer. */
    private static final String ROUTES = "/api/admin/embeddings/";

    /** The status route. */
    private static final String STATUS_ROUTE = ROUTES + NoteEmbeddings.NAME;

    /** The run-now route. */
    private static final String RUN = STATUS_ROUTE + "/run";

    /** The role of the operator routes. */
    private static final String OPERATOR = "ADMIN";

    /** A writer of notes. */
    private static final String WRITER = "writer";

    /** The reason of a sweep that queued batches. */
    private static final String QUEUED = "QUEUED";

    /** The role of a note writer. */
    private static final String USER = "USER";

    /** The body of a note. */
    private static final String BODY = "{\"text\":\"%s\"}";

    /** Matches the id a created row answers with. */
    private static final Pattern ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    /** The longest wait for the background jobs. */
    private static final Duration WAIT = Duration.ofSeconds(30);

    /** How long after a refusal the quota opens again. */
    private static final Duration REOPENS = Duration.ofSeconds(3);

    /** The path of the reason in a sweep. */
    private static final String REASON = "$.reason";

    /** A note about rain. */
    private static final String RAIN = "rain and umbrella";

    /** The port the application bound to. */
    @LocalServerPort
    private int port;

    /** Mints the tokens. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The fake embedding model. */
    @Autowired
    private KeywordEmbeddings embeddings;

    /** Tells which notes have a vector. */
    @Autowired
    private ReactiveVectorCatalogPort catalog;

    /** Changes a note behind the REST surface, as another writer would. */
    @Autowired
    private DatabaseClient database;

    private WebTestClient as(final String subject, final String... roles) {

        final WebTestClient.Builder builder = WebTestClient.bindToServer().baseUrl("http://localhost:" + port);

        if (roles.length > 0) {

            builder.defaultHeader(HttpHeaders.AUTHORIZATION,
                "Bearer " + jwtTestFactory.mintForSubjectWithClaims(subject, TENANT, roles));
        }
        return builder.build();
    }

    private WebTestClient admin() {

        return as("operator", OPERATOR);
    }

    private IndexStatus status() {

        return admin().get()
            .uri(STATUS_ROUTE)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(IndexStatus.class)
            .returnResult()
            .getResponseBody();
    }

    private void runAndSettle() {

        admin().post().uri(RUN).exchange().expectStatus().isOk();
        await().atMost(WAIT).until(() -> status().pending() == 0);
    }

    private String write(final String owner, final String text) {

        final byte[] body = as(owner, USER).post()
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
        return matcher.group(1);
    }

    private boolean embedded(final String id) {

        return ReactorFlow.toMono(catalog.metadata(null, List.of(id))).block().containsKey(id);
    }

    private String search(final String owner, final String query) {

        return as(owner, USER).get()
            .uri(builder -> builder.path(NOTES + "/semantic-search").queryParam("q", query).build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
    }

    @BeforeEach
    void startFromAnIndexedCollection() {

        runAndSettle();
    }

    @AfterEach
    void recoverTheModel() {

        embeddings.failWith(null);
    }

    @Test
    void shouldRefuseTheOperatorRoutesToAnonymousCallersAndNonOperators() {

        as("anonymous").post().uri(RUN).exchange().expectStatus().isUnauthorized();
        as(WRITER, USER).post().uri(RUN).exchange().expectStatus().isForbidden();
        as(WRITER, USER).get().uri(STATUS_ROUTE).exchange().expectStatus().isForbidden();
        admin().post().uri(ROUTES + "no-such-collection/run").exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldEmbedNewNotesInTheBackgroundSoTheyAreSearchableByMeaning() {

        final String owner = "ivy-" + UUID.randomUUID();
        final IndexStatus before = status();
        write(owner, RAIN);
        write(owner, "pasta recipe for dinner");

        assertThat(status().pending()).isEqualTo(2);
        admin().post().uri(RUN).exchange().expectStatus().isOk().expectBody().jsonPath(REASON).isEqualTo(QUEUED);
        await().atMost(WAIT).until(() -> status().pending() == 0);

        assertThat(status().rows()).isEqualTo(before.rows() + 2);
        assertThat(search(owner, "storm")).contains("\"mode\":\"semantic\"").contains(RAIN);
    }

    @Test
    void shouldEmbedChangedNoteAgainAndRemoveTheVectorOfDeletedNoteCountingLiveNotesOnly() {

        final String owner = "jack-" + UUID.randomUUID();
        final String changed = write(owner, RAIN);
        final String deleted = write(owner, "guitar songs");
        runAndSettle();
        final IndexStatus before = status();

        database.sql("UPDATE note SET text = 'pasta and dinner' WHERE id = CAST(:id AS uuid)")
            .bind("id", changed)
            .fetch()
            .rowsUpdated()
            .block();
        as(owner, USER).delete().uri(NOTES + "/{id}", deleted).exchange().expectStatus().isNoContent();

        assertThat(status())
            .isEqualTo(new IndexStatus(NoteEmbeddings.NAME, before.rows() - 1, before.current() - 2, 1, 0));

        admin().post().uri(RUN).exchange().expectStatus().isOk().expectBody().jsonPath("$.removed").isEqualTo(1);
        await().atMost(WAIT).until(() -> status().pending() == 0);

        assertThat(embedded(deleted)).isFalse();
        assertThat(search(owner, "recipe")).contains("pasta and dinner").doesNotContain("guitar");
    }

    @Test
    void shouldResumeByItselfWhenTheEmbeddingQuotaIsSpentMidRun() {

        final String owner = "kim-" + UUID.randomUUID();
        final String id = write(owner, RAIN);
        final int before = embeddings.calls();
        embeddings.failWith(new QuotaExhausted("rpd", Instant.now().plus(REOPENS)));

        admin().post().uri(RUN).exchange().expectStatus().isOk().expectBody().jsonPath(REASON).isEqualTo(QUEUED);
        await().atMost(WAIT).until(() -> embeddings.calls() > before);
        embeddings.failWith(null);

        assertThat(embedded(id)).isFalse();
        await().atMost(WAIT).until(() -> embedded(id));
        assertThat(status().pending()).isZero();
    }
}
