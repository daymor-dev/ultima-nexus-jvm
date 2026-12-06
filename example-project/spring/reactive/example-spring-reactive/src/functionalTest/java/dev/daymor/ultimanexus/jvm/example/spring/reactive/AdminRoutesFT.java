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
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end proof of the operator routes on the reactive stack: {@code 401} without a token, {@code 403} to a
 * signed-in caller without the configured role, {@code 200} to an administrator for the schedule list, the run-now
 * route, the AI quota status and the job counts, and {@code 409} to a second run-now while the first is going.
 *
 * <p>
 * The application is the real one, so the test also fails when the routes are not mounted (the auto-configuration
 * ordered ahead of the beans it is conditional on) or when the {@code /api} prefix is not applied.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
class AdminRoutesFT {

    /** Selects the example schedule in the listing. */
    private static final String ROLLUP = "$[?(@.name == '" + DigestRollup.NAME + "')]";

    /** The field naming a typed error. */
    private static final String CODE = "$.code";

    /** How a run that worked is reported. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** The schedule collection. */
    private static final String SCHEDULES = "/api/admin/schedules";

    /** Runs the example schedule now. */
    private static final String RUN = SCHEDULES + "/" + DigestRollup.NAME + "/run";

    /** Starts the example schedule's run without waiting for it. */
    private static final String START = SCHEDULES + "/" + DigestRollup.NAME + "/runs";

    /** Picks the run identifier out of the answer that started it. */
    private static final java.util.regex.Pattern RUN_ID
        = java.util.regex.Pattern.compile("\"run\":\\{\"id\":\"([A-Za-z0-9_-]+)\"");

    /** The count of digests the run reports. */
    private static final String DIGESTS = "$.detail.counts.digests";

    /** A run identifier that is none. */
    private static final String ANYTHING = "/anything";

    /** The AI quota status. */
    private static final String QUOTA = "/api/admin/quota";

    /** The job counts. */
    private static final String JOBS = "/api/admin/jobs";

    /** The role of an ordinary signed-in caller. */
    private static final String USER = "USER";

    /** The role the operator routes require. */
    private static final String ADMIN = "ADMIN";

    /** How long the test waits for a run in progress to show. */
    private static final Duration WAIT = Duration.ofSeconds(10);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        final WebTestClient anonymous = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        anonymous.get().uri(SCHEDULES).exchange().expectStatus().isUnauthorized();
        anonymous.get().uri(QUOTA).exchange().expectStatus().isUnauthorized();
        anonymous.get().uri(JOBS).exchange().expectStatus().isUnauthorized();
        anonymous.post().uri(RUN).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void shouldAnswerForbiddenWithTypedBodyWhenCallerLacksTheRole() {

        as(USER).get()
            .uri(SCHEDULES)
            .exchange()
            .expectStatus()
            .isForbidden()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("forbidden");
        as(USER).get().uri(QUOTA).exchange().expectStatus().isForbidden();
        as(USER).get().uri(JOBS).exchange().expectStatus().isForbidden();
        as(USER).post().uri(RUN).exchange().expectStatus().isForbidden();
    }

    @Test
    void shouldListTheScheduleToAnAdministrator() {

        as(ADMIN).get()
            .uri(SCHEDULES)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(ROLLUP + ".kind")
            .isEqualTo("FIXED_DELAY")
            .jsonPath(ROLLUP + ".enabled")
            .isEqualTo(true);
    }

    @Test
    void shouldShowTheQuotaStatusToAnAdministrator() {

        as(ADMIN).get()
            .uri(QUOTA)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.exhausted")
            .isEqualTo(false)
            .jsonPath("$.chat[0].limit")
            .isNumber();
    }

    @Test
    void shouldShowTheJobCountsOfEveryStateToAnAdministrator() {

        as(ADMIN).get()
            .uri(JOBS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.counts.PENDING")
            .isNumber()
            .jsonPath("$.counts.FAILED")
            .isNumber();
    }

    @Test
    void shouldAnswerNotFoundWhenNoScheduleHasTheName() {

        as(ADMIN).post()
            .uri(SCHEDULES + "/no-such-schedule/run")
            .exchange()
            .expectStatus()
            .isNotFound()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("schedule-not-found");
    }

    @Test
    void shouldRunTheScheduleNowAndAnswerConflictToSecondRunWhileItGoes() {

        final CompletableFuture<byte[]> first = CompletableFuture.supplyAsync(() -> as(ADMIN).post()
            .uri(RUN)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.outcome")
            .isEqualTo(SUCCEEDED)
            .jsonPath("$.detail.reason")
            .isEqualTo("COMPLETED")
            .jsonPath("$.detail.messageKey")
            .isEqualTo("ultima-nexus.schedule.run.completed")
            .jsonPath(DIGESTS)
            .isEqualTo(DigestRollup.DIGEST_COUNT)
            .returnResult()
            .getResponseBody());

        await().atMost(WAIT)
            .untilAsserted(() -> as(ADMIN).get()
                .uri(SCHEDULES)
                .exchange()
                .expectBody()
                .jsonPath(ROLLUP + ".runNowInProgress")
                .isEqualTo(true));

        as(ADMIN).post()
            .uri(RUN)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.CONFLICT)
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("schedule-running");

        assertThat(first.orTimeout(WAIT.toSeconds(), java.util.concurrent.TimeUnit.SECONDS).join()).isNotEmpty();
        as(ADMIN).get()
            .uri(SCHEDULES)
            .exchange()
            .expectBody()
            .jsonPath(ROLLUP + ".lastRun.outcome")
            .isEqualTo(SUCCEEDED)
            .jsonPath(ROLLUP + ".lastRun.detail.counts.digests")
            .isEqualTo((int) DigestRollup.DIGEST_COUNT);
    }

    @Test
    void shouldStartTheRunAtOnceAndFollowItToItsEndByItsIdentifier() {

        final String started = new String(as(ADMIN).post()
            .uri(START)
            .exchange()
            .expectStatus()
            .isAccepted()
            .expectBody()
            .jsonPath("$.run.kind")
            .isEqualTo("SCHEDULE")
            .jsonPath("$.report.state")
            .isEqualTo("RUNNING")
            .returnResult()
            .getResponseBody(), java.nio.charset.StandardCharsets.UTF_8);
        final java.util.regex.Matcher id = RUN_ID.matcher(started);

        assertThat(id.find()).isTrue();
        await().atMost(WAIT)
            .untilAsserted(() -> as(ADMIN).get()
                .uri(START + "/" + id.group(1))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.state")
                .isEqualTo("DONE")
                .jsonPath("$.messageKey")
                .isEqualTo("ultima-nexus.run.state.done")
                .jsonPath(DIGESTS)
                .isEqualTo((int) DigestRollup.DIGEST_COUNT)
                .jsonPath("$.timing.finishedAt")
                .isNotEmpty());
    }

    @Test
    void shouldRefuseToFollowRunToOutsiderAndBadIdentifier() {

        as(USER).get().uri(START + ANYTHING).exchange().expectStatus().isForbidden();
        as(ADMIN).get()
            .uri(START + ANYTHING)
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath(CODE)
            .isEqualTo("invalid-run-id");
    }

    private WebTestClient as(final String role) {

        return AuthenticatedWebTestClients.boundTo(port, jwtTestFactory, role);
    }
}
