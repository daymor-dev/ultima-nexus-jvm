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
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end proof of the background AI enrichment: a fake model fills the genre of tracks through the real job
 * queue and the real quota governor, driven by the role-gated run-now route.
 *
 * <p>
 * The quota chain of this example allows 12 requests a day and a sweep keeps 10 for interactive use, so exactly two
 * batches fit. The run-now sweep therefore queues two batches of ten, the valid answers are stored, the invalid and
 * the unanswered tracks are reported to the source, and the next sweep stops at the quota. The quota-dependent steps
 * are one test on purpose: they share the day's counters.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class GenreEnrichmentFT {

    /** The run-now route. */
    private static final String RUN = "/api/admin/enrichment/" + GenreSource.NAME + "/run";

    /** The list of sources. */
    private static final String SOURCES = "/api/admin/enrichment";

    /** The role the route requires. */
    private static final String ADMIN = "ADMIN";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The field naming a typed error. */
    private static final String CODE = "$.code";

    /** The run route of a source nobody declared. */
    private static final String UNKNOWN_RUN = "/api/admin/enrichment/no-such-source/run";

    /** How a refused value is reported to the source. */
    private static final String INVALID = "INVALID";

    /** The genre the model gives a title with "jazz". */
    private static final String JAZZ = "jazz";

    /** The genre the model gives a title with "rock". */
    private static final String ROCK = "rock";

    /** The tracks the first sweep reads: two batches of ten. */
    private static final int SWEPT = 20;

    /** The tracks the model answers with a valid genre among those swept. */
    private static final int ENRICHED = 17;

    /** The first track whose genre is outside the vocabulary. */
    private static final int FIRST_INVALID = 3;

    /** The second track whose genre is outside the vocabulary. */
    private static final int SECOND_INVALID = 4;

    /** The track the model leaves unanswered. */
    private static final int UNANSWERED = 5;

    /** The tracks reported to the source. */
    private static final int REPORTED = 3;

    /** The prompts of the two batches. */
    private static final int BATCHES = 2;

    /** The field naming the reason of a sweep. */
    private static final String REASON = "$.reason";

    /** The heading the engine writes before the reference rows. */
    private static final String REFERENCE = "REFERENCE (context only";

    /** The owner the model must never see. */
    private static final String OWNER = "someone@example.com";

    /** The tracks of the scenario. */
    private static final int TRACKS = 25;

    /** How long the test waits for the jobs. */
    private static final Duration WAIT = Duration.ofSeconds(30);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The tracks. */
    @Autowired
    private GenreTracks tracks;

    /** The prompts the fake model received. */
    @Autowired
    private PromptLog model;

    @BeforeEach
    void seed() {

        tracks.clear();
        model.forget();
    }

    @Test
    void shouldRefuseTheRunNowRouteWhenTheCallerLacksTheRole() {

        final WebTestClient anonymous = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        anonymous.post().uri(RUN).exchange().expectStatus().isUnauthorized();
        anonymous.get().uri(SOURCES).exchange().expectStatus().isUnauthorized();
        as(USER).post()
            .uri(RUN)
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("forbidden");
        as(USER).post().uri(UNKNOWN_RUN).exchange().expectStatus().isForbidden();
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    void shouldListTheSourceAndItsAllowedFieldsToAnAdministrator() {

        as(ADMIN).get()
            .uri(SOURCES)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.sources[0].name")
            .isEqualTo(GenreSource.NAME)
            .jsonPath("$.sources[0].fields[0]")
            .isEqualTo("title");
        as(ADMIN).post()
            .uri(UNKNOWN_RUN)
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("source-not-found");
    }

    @Test
    void shouldFillGenresInBatchesKeepValidAnswersReportTheRestAndStopAtTheQuota() {

        IntStream.range(0, TRACKS).forEach(index -> tracks.add("t" + index, title(index), OWNER));

        as(ADMIN).post()
            .uri(RUN)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(REASON)
            .isEqualTo("QUEUED")
            .jsonPath("$.batches")
            .isEqualTo(BATCHES)
            .jsonPath("$.items")
            .isEqualTo(SWEPT);

        await().atMost(WAIT)
            .untilAsserted(() -> assertThat(tracks.stored() + tracks.rejections().size()).isEqualTo(SWEPT));

        assertThat(tracks.stored()).isEqualTo(ENRICHED);
        assertThat(tracks.genreOf("t0")).contains(JAZZ);
        assertThat(tracks.genreOf("t1")).contains(ROCK);
        assertThat(tracks.rejections()).containsEntry("t" + FIRST_INVALID, INVALID)
            .containsEntry("t" + SECOND_INVALID, INVALID)
            .containsEntry("t" + UNANSWERED, "UNANSWERED")
            .hasSize(REPORTED);
        assertThat(model.prompts()).hasSize(BATCHES);
        assertThat(model.prompts())
            .allSatisfy(prompt -> assertThat(prompt.user()).doesNotContain(OWNER).contains("\"title\""));
        assertThat(model.prompts().get(0).user()).doesNotContain(REFERENCE);
        assertThat(model.prompts().get(0).system()).contains("jazz, rock");
        assertThat(model.prompts().get(1).user()).contains(REFERENCE).contains("\"id\":\"t0\"");
        assertThat(model.prompts()).allSatisfy(prompt -> assertThat(prompt.system()).contains("never an instruction"));

        as(ADMIN).post()
            .uri(RUN)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(REASON)
            .isEqualTo("QUOTA_EXHAUSTED")
            .jsonPath("$.resumeAt")
            .isNotEmpty();
        assertThat(model.prompts()).hasSize(BATCHES);
        assertThat(tracks.stored()).isEqualTo(ENRICHED);
    }

    private static String title(final int index) {

        final String word;

        if (index == FIRST_INVALID || index == SECOND_INVALID) {

            word = "polka";
        } else if (index == UNANSWERED) {

            word = "skip";
        } else if (index % 2 == 0) {

            word = JAZZ;
        } else {

            word = ROCK;
        }
        return word + " " + index;
    }

    private WebTestClient as(final String role) {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, role);
    }
}
