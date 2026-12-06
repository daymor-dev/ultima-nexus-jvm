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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end proof of the enrichment trigger: a tune created through the generated REST route gets its genre at once,
 * through the real job queue and the real quota governor, with no sweep.
 *
 * <p>
 * The context has a database and a quota of its own (its application name differs), because the quota of the shared
 * context is spent by {@link GenreEnrichmentFT} and a job of one context must not be claimed by another. Its chain
 * allows 14 requests a day and 10 are kept for interactive use, so four model calls fit; the quota-dependent steps are
 * one test on purpose, because they share the day's counters. The model is restated whole: Spring Boot binds a list
 * from the one property source that defines it, so an element set here replaces the application's element instead of
 * changing one of its fields.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.application.name=reactive-example-enrichment-trigger",
    "ultima-nexus.ai.quota.chat-models[0].id=fake-genre-model", "ultima-nexus.ai.quota.chat-models[0].rpm=600",
    "ultima-nexus.ai.quota.chat-models[0].rpd=14"
})
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class TuneGenreTriggerFT {

    /** The generated REST route of the tunes. */
    private static final String TUNES = "/api/tunes";

    /** The operator routes of the enrichment. */
    private static final String ENRICHMENT = "/api/admin/enrichment/";

    /** The run-now route of the tune source. */
    private static final String RUN = ENRICHMENT + TuneGenreSource.NAME + "/run";

    /** The enqueue route of the tune source. */
    private static final String ENQUEUE = ENRICHMENT + TuneGenreSource.NAME + "/enqueue";

    /** The field naming a typed error. */
    private static final String CODE = "$.code";

    /** The field naming the reason of an enqueue. */
    private static final String REASON = "$.reason";

    /** The genre the model gives a title with "jazz". */
    private static final String JAZZ = "jazz";

    /** The genre the model gives a title with "rock". */
    private static final String ROCK = "rock";

    /** The title of the first tune. */
    private static final String FIRST_TITLE = "jazz one";

    /** The title of the first tune once renamed. */
    private static final String RENAMED = "jazz one remastered";

    /** The model calls the quota leaves this context. */
    private static final int CALLS = 4;

    /** The field of the identifiers in the enqueue body. */
    private static final String IDS = "ids";

    /** How long the test waits for a job. */
    private static final Duration WAIT = Duration.ofSeconds(30);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The prompts the fake model received. */
    @Autowired
    private PromptLog model;

    /** Clears the tables between tests. */
    @Autowired
    private DatabaseClient database;

    @BeforeEach
    void clear() {

        database.sql("DELETE FROM tune").then().block();
        model.forget();
    }

    @Test
    void shouldEnrichTheTuneAtOnceSkipItWhileEnrichedEnrichItAgainOnceClearedAndStopAtTheQuota() {

        final UUID first = create(FIRST_TITLE);

        await().atMost(WAIT).untilAsserted(() -> assertThat(genreOf(first)).isEqualTo(JAZZ));
        assertThat(model.prompts()).hasSize(1);

        update(first, RENAMED, JAZZ);
        final UUID second = create("rock two");

        await().atMost(WAIT).untilAsserted(() -> assertThat(genreOf(second)).isEqualTo(ROCK));
        assertThat(askedFor(first)).isEqualTo(1);

        update(first, RENAMED, null);

        await().atMost(WAIT).untilAsserted(() -> assertThat(genreOf(first)).isEqualTo(JAZZ));
        assertThat(askedFor(first)).isEqualTo(2);

        final UUID third = create("jazz three");

        admin().post().uri(RUN).exchange().expectStatus().isOk();
        await().atMost(WAIT).untilAsserted(() -> assertThat(genreOf(third)).isEqualTo(JAZZ));
        assertThat(askedFor(third)).isEqualTo(1);
        assertThat(model.prompts()).hasSize(CALLS);

        final UUID fourth = create("rock four");

        admin().post()
            .uri(ENQUEUE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of(fourth.toString())))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(REASON)
            .isEqualTo("QUOTA_EXHAUSTED")
            .jsonPath("$.deferred")
            .isEqualTo(1)
            .jsonPath("$.resumeAt")
            .isNotEmpty();
        assertThat(genreOf(fourth)).isNull();
        assertThat(model.prompts()).hasSize(CALLS);
    }

    @Test
    void shouldRefuseTheEnqueueRouteWhenTheCallerLacksTheRole() {

        final WebTestClient anonymous = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        anonymous.post()
            .uri(ENQUEUE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of(UUID.randomUUID().toString())))
            .exchange()
            .expectStatus()
            .isUnauthorized();
        AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, "USER")
            .post()
            .uri(ENQUEUE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of(UUID.randomUUID().toString())))
            .exchange()
            .expectStatus()
            .isForbidden();
    }

    @Test
    void shouldAnswerTypedErrorsWhenTheIdsCannotBeEnqueued() {

        final String ghost = UUID.randomUUID().toString();

        admin().post()
            .uri(ENQUEUE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of(ghost)))
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("row-not-found")
            .jsonPath("$.ids[0]")
            .isEqualTo(ghost);
        admin().post()
            .uri(ENQUEUE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of("not an id")))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("invalid-ids");
        admin().post()
            .uri(ENRICHMENT + "no-such-source/enqueue")
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of(IDS, List.of(ghost)))
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("source-not-found");
        assertThat(model.prompts()).isEmpty();
    }

    private UUID create(final String title) {

        final TuneView created = admin().post()
            .uri(TUNES)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("title", title))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(TuneView.class)
            .returnResult()
            .getResponseBody();

        assertThat(created).isNotNull();
        return created.id();
    }

    private void update(final UUID id, final String title, final @Nullable String genre) {

        admin().put()
            .uri(TUNES + "/" + id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new TuneView(id, title, genre))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private @Nullable String genreOf(final UUID id) {

        final TuneView tune = admin().get()
            .uri(TUNES + "/" + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(TuneView.class)
            .returnResult()
            .getResponseBody();

        assertThat(tune).isNotNull();
        return tune.genre();
    }

    private long askedFor(final UUID id) {

        return model.prompts().stream().filter(prompt -> prompt.user().contains("\"id\":\"" + id + "\"")).count();
    }

    private WebTestClient admin() {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    /**
     * A tune as the REST route reads and writes it.
     *
     * @param id    the identifier.
     * @param title the title.
     * @param genre the genre, {@code null} until enriched.
     */
    record TuneView(UUID id, String title, @Nullable String genre) {}
}
