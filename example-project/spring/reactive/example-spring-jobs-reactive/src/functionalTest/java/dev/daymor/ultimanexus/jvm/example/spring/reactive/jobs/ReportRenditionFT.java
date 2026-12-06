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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.jobs;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for the durable background-job queue on the
 * reactive stack.
 *
 * <p>
 * Every rendition is asked for over HTTP and observed through the report's
 * status listing, the way a client sees it, while the real worker claims,
 * runs, retries, gives up and recovers the jobs against a real PostgreSQL
 * database. Each test renders for a report of its own, so the per-report
 * ordering of one test never holds up another.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
// The framework's filter chain is on by default and ends in anyExchange().authenticated(). Nothing in this
// application is secured, so there is no rule for it to enforce and leaving it on would serve every endpoint
// behind a credential this test has none of.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class ReportRenditionFT {

    /** The job state field of a listed rendition. */
    private static final String STATE = "state";

    /** The attempt-count field of a listed rendition. */
    private static final String ATTEMPTS = "attempts";

    /** The job identifier field of a listed rendition. */
    private static final String ID = "id";

    /** The last-error field of a listed rendition. */
    private static final String LAST_ERROR = "lastError";

    /** A rendition that finished. */
    private static final String SUCCEEDED = "SUCCEEDED";

    /** A rendition that was given up. */
    private static final String FAILED = "FAILED";

    /** A rendition withdrawn before it ran. */
    private static final String CANCELLED = "CANCELLED";

    /** A rendition being rendered. */
    private static final String RUNNING = "RUNNING";

    /** A rendition waiting to be rendered. */
    private static final String PENDING = "PENDING";

    /** How many attempts a rendition gets before it is given up. */
    private static final int ALL_ATTEMPTS = 3;

    /** Separates a path from what follows it. */
    private static final String SLASH = "/";

    /** How long a rendition may take to reach the awaited state. */
    private static final Duration SETTLE_TIMEOUT = Duration.ofSeconds(30);

    /** How often the listing is read while waiting. */
    private static final Duration POLL = Duration.ofMillis(200);

    /** How long ago the lost worker's lease lapsed. */
    private static final Duration LAPSED = Duration.ofMinutes(1);

    /** Records a job as claimed by a worker that stopped before finishing it. */
    private static final String INSERT_ABANDONED = "INSERT INTO background_job (id, kind, job_key, key_policy, "
        + "payload, state, attempts, due_at, claim_token, enqueued_at, updated_at) VALUES (:id, :kind, :key, "
        + "'REPLACE', :payload, 'RUNNING', 1, :lapsed, 'stopped-worker', :lapsed, :lapsed)";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The queue, for what a client cannot ask over HTTP. */
    @Autowired
    private ReactiveJobQueuePort jobQueue;

    /** The client a lost worker's leftover row is written through. */
    @Autowired
    private DatabaseClient databaseClient;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient client;

    @BeforeEach
    void bindClient() {

        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void shouldRenderTheReportInTheBackgroundWhenAsked() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.RENDER);

        assertThat(awaitJob(report, job, inState(SUCCEEDED))).containsEntry(ATTEMPTS, 1);
    }

    @Test
    void shouldRenderOnTheRetryWhenTheFirstAttemptFails() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.FLAKY);

        assertThat(awaitJob(report, job, inState(SUCCEEDED))).containsEntry(ATTEMPTS, 2);
    }

    @Test
    void shouldGiveUpWithTheLastErrorWhenEveryAttemptFails() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.BROKEN);

        assertThat(awaitJob(report, job, inState(FAILED))).containsEntry(ATTEMPTS, ALL_ATTEMPTS)
            .containsEntry(LAST_ERROR, "The report template could not be rendered.");
    }

    @Test
    void shouldGiveUpAtOnceWhenNoRetryCanChangeTheOutcome() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.REJECTED);

        assertThat(awaitJob(report, job, inState(FAILED))).containsEntry(ATTEMPTS, 1);
    }

    @Test
    void shouldStopTheAttemptAndRetryWhenItOutlivesItsDeadline() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.HANG);

        assertThat(awaitJob(report, job, status -> status.containsKey(LAST_ERROR)).get(LAST_ERROR)).asString()
            .contains("did not finish within");
    }

    @Test
    void shouldHandBackAndRenderTheJobWhenItsWorkerStoppedMidRendering() {

        final UUID report = UUID.randomUUID();
        final String job = UUID.randomUUID().toString();
        final LocalDateTime lapsed = LocalDateTime.now(ZoneOffset.UTC).minus(LAPSED);
        databaseClient.sql(INSERT_ABANDONED)
            .bind(ID, job)
            .bind("kind", ReportRenderer.KIND)
            .bind("key", report.toString())
            .bind("payload", ReportRenderer.RENDER)
            .bind("lapsed", lapsed)
            .fetch()
            .rowsUpdated()
            .block(SETTLE_TIMEOUT);

        assertThat(awaitJob(report, job, inState(SUCCEEDED))).containsEntry(ATTEMPTS, 2);
    }

    @Test
    void shouldCancelTheWaitingRenditionWhenNewerOneReplacesIt() {

        final UUID report = UUID.randomUUID();
        final String slow = request(report, ReportRenderer.SLOW);
        awaitJob(report, slow, inState(RUNNING));
        final String replaced = request(report, ReportRenderer.RENDER);
        request(report, ReportRenderer.RENDER);

        assertThat(awaitJob(report, replaced, inState(CANCELLED))).containsKey(LAST_ERROR);
    }

    @Test
    void shouldRecordOneJobWhenTheSameDedupeKeyIsEnqueuedTwice() {

        final JobRequest request
            = JobRequest.of(ReportRenderer.KIND, UUID.randomUUID().toString(), ReportRenderer.RENDER)
                .withDedupeKey("edition-1");
        final Job first = Objects.requireNonNull(ReactorFlow.toMono(jobQueue.enqueue(request)).block(SETTLE_TIMEOUT));

        assertThat(ReactorFlow.toMono(jobQueue.enqueue(request)).block(SETTLE_TIMEOUT)).extracting(Job::id)
            .isEqualTo(first.id());
    }

    @Test
    void shouldGiveTheFailedRenditionFreshAttemptsWhenRetried() {

        final UUID report = UUID.randomUUID();
        final String job = request(report, ReportRenderer.REJECTED);
        awaitJob(report, job, inState(FAILED));

        client.post()
            .uri(renditions(report) + SLASH + job + "/retry")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.attempts")
            .isEqualTo(0);
    }

    @Test
    void shouldWithdrawTheWaitingRenditionWhenCancelled() {

        final UUID report = UUID.randomUUID();
        final String slow = request(report, ReportRenderer.SLOW);
        awaitJob(report, slow, inState(RUNNING));
        final String waiting = request(report, ReportRenderer.RENDER);

        client.delete()
            .uri(renditions(report) + SLASH + waiting)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.state")
            .isEqualTo(CANCELLED);
    }

    private String request(final UUID report, final String instruction) {

        final Map<String,
            Object> job = client.post()
                .uri(uri -> uri.path(renditions(report)).queryParam("instruction", instruction).build())
                .exchange()
                .expectStatus()
                .isAccepted()
                .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
        assertThat(job).containsEntry(STATE, PENDING);
        return String.valueOf(job.get(ID));
    }

    private Map<String, Object> awaitJob(
        final UUID report, final String job, final Predicate<Map<String, Object>> condition) {

        return await().atMost(SETTLE_TIMEOUT).pollInterval(POLL).until(() -> {

            final List<Map<String, Object>> jobs = client.get()
                .uri(renditions(report))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBodyList(new ParameterizedTypeReference<Map<String, Object>>() {})
                .returnResult()
                .getResponseBody();
            return jobs.stream().filter(status -> job.equals(status.get(ID))).findFirst().orElse(Map.of());
        }, status -> !status.isEmpty() && condition.test(status));
    }

    private static String renditions(final UUID report) {

        return "/api/reports/" + report + "/renditions";
    }

    private static Predicate<Map<String, Object>> inState(final String expected) {

        return status -> expected.equals(status.get(STATE));
    }
}
