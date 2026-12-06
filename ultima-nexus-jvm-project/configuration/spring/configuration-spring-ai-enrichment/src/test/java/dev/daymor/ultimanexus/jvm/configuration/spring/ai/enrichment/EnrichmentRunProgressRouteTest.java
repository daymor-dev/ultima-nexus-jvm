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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.ReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunFailure;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.Allowance;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The route that follows a run, on the reactive and the servlet controller: the run the start routes name is read from
 * the batches in the queue, and only for the caller, the source and the retention the route allows.
 */
@DisplayName("Enrichment run progress routes")
class EnrichmentRunProgressRouteTest {

    /** The role of the route. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** The moment the routes read. */
    private static final Instant NOW = Instant.parse("2026-11-18T12:00:00Z");

    /** How long a run can be followed. */
    private static final Duration RETENTION = Duration.ofHours(1);

    /** Text that is not an identifier. */
    private static final String GARBAGE = "garbage";

    /** The name of the test caller. */
    private static final String CALLER = "someone";

    /** The credential of the test caller. */
    private static final String PASSWORD = "secret";

    /** The payload of every batch. */
    private static final String PAYLOAD = "1|a,b";

    /** The batch's attempts when it was given up. */
    private static final int SPENT = 3;

    /** The key of a provider outage. */
    private static final String UNAVAILABLE_KEY = "ultima-nexus.run.failure.ai-provider-unavailable";

    /** What the failing batch said about itself. */
    private static final String BUSY = "The AI provider is overloaded.";

    /** The expected failure. */
    private static final RunFailure OUTAGE = new RunFailure(UNAVAILABLE_KEY, BUSY);

    /** The last error as the job store keeps it. */
    private static final String UNAVAILABLE_STORED = "[" + UNAVAILABLE_KEY + "] " + BUSY;

    /** The seconds after now the batch runs again. */
    private static final int RETRY_IN = 300;

    /** The source. */
    private final Stubs.Source source = new Stubs.Source();

    /** The queue. */
    private final ListedQueue queue = new ListedQueue();

    /** The engine. */
    private final EnrichmentEngine engine = new EnrichmentEngine(List.of(source), Stubs.model(), queue,
        () -> Mono.just(Allowance.unlimited()), Clock.fixed(NOW, ZoneOffset.UTC));

    /** The rules the routes share, on a fixed clock. */
    private final RunRoutes runs = new RunRoutes(Clock.fixed(NOW, ZoneOffset.UTC), RETENTION);

    /** The reactive controller. */
    private final EnrichmentAdminController reactive = new EnrichmentAdminController(engine, settings(), runs);

    /** The servlet controller. */
    private final ServletEnrichmentAdminController servlet
        = new ServletEnrichmentAdminController(engine, settings(), runs);

    private static AiEnrichmentProperties settings() {

        return new AiEnrichmentProperties(true, 0, Duration.ofMinutes(1),
            new AiEnrichmentProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEnrichmentProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO), new AdminProperties.Group(ROLE));
    }

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static <T> Mono<T> as(final String authority, final Mono<T> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken(CALLER, PASSWORD, authority)));
    }

    private static void signedInAs(final String authority) {

        SecurityContextHolder.getContext()
            .setAuthentication(new TestingAuthenticationToken(CALLER, PASSWORD, authority));
    }

    private static String idOf(final String kind, final Instant startedAt) {

        return RunRef.of(new RunHandle(kind, Stubs.NAME, startedAt, 1)).id();
    }

    private ResponseEntity<Object> read(final String runId) {

        return as(OPERATOR, reactive.progress(Stubs.NAME, runId)).block();
    }

    private void listBatch(final JobState state, final int attempts) {

        queue.list(new Job("j1", JobRequest.of(EnrichmentEngine.JOB_KIND, Stubs.NAME, PAYLOAD), state, attempts, null,
            NOW, NOW.minusSeconds(1)));
    }

    @Test
    @DisplayName("should name the run in the answer of the run, enqueue and reprocess routes, followable at once")
    void shouldNameTheRunInEveryStartRoute() {

        final ResponseEntity<Object> sweep = as(OPERATOR, reactive.run(Stubs.NAME)).block();
        final ResponseEntity<Object> enqueued
            = as(OPERATOR, reactive.enqueue(Stubs.NAME, Mono.just(new EnqueueRequest(List.of(Stubs.ROW))))).block();
        final ResponseEntity<Object> redone = as(OPERATOR,
            reactive.reprocess(Stubs.NAME, Mono.just(new ReprocessBody(List.of(Stubs.ROW), null, null, null)))).block();

        for (final RunRef run: List.of(((SweepView) sweep.getBody()).run(), ((EnqueueView) enqueued.getBody()).run(),
            ((ReprocessStarted) redone.getBody()).run())) {

            assertThat(run.kind()).isEqualTo(RunHandle.ENRICHMENT);
            assertThat(run.name()).isEqualTo(Stubs.NAME);
            assertThat(run.handle()).hasValueSatisfying(handle -> {

                assertThat(handle.batches()).isEqualTo(1);
                assertThat(handle.startedAt()).isEqualTo(NOW);
            });
        }
    }

    @Test
    @DisplayName("should answer the report of the batches in the queue, the same on both stacks")
    void shouldAnswerTheReportOfTheBatches() {

        listBatch(JobState.RUNNING, 1);
        final String id = idOf(RunHandle.ENRICHMENT, NOW);

        signedInAs(OPERATOR);
        final ResponseEntity<Object> blocking = servlet.progress(Stubs.NAME, id).toCompletableFuture().join();
        final ResponseEntity<Object> reading = read(id);

        for (final ResponseEntity<Object> response: List.of(blocking, reading)) {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isInstanceOfSatisfying(RunReport.class, report -> {

                assertThat(report.state()).isEqualTo(RunState.RUNNING);
                assertThat(report.batches().planned()).isEqualTo(1);
                assertThat(report.rows().planned()).isEqualTo(2);
                assertThat(report.messageKey()).isEqualTo("ultima-nexus.run.state.running");
                assertThat(report.run().id()).isEqualTo(id);
            });
        }
    }

    @Test
    @DisplayName("should report done with the finish time once the batch succeeded")
    void shouldReportDone() {

        listBatch(JobState.SUCCEEDED, 1);

        assertThat(read(idOf(RunHandle.ENRICHMENT, NOW)).getBody()).isInstanceOfSatisfying(RunReport.class, report -> {

            assertThat(report.state()).isEqualTo(RunState.DONE);
            assertThat(report.timing().finishedAt()).isEqualTo(NOW);
            assertThat(report.rows().done()).isEqualTo(2);
        });
    }

    private List<RunReport> reportsOnBothStacks(final String id) {

        signedInAs(OPERATOR);

        return Stream.of(servlet.progress(Stubs.NAME, id).toCompletableFuture().join(), read(id))
            .map(ResponseEntity::getBody)
            .map(RunReport.class::cast)
            .toList();
    }

    @Test
    @DisplayName("should report a batch waiting to retry as running, with when and why, never done")
    void shouldReportTheRetryAndItsReasonWhileTheBatchWaits() {

        queue.list(new Job("j1", JobRequest.of(EnrichmentEngine.JOB_KIND, Stubs.NAME, PAYLOAD), JobState.PENDING, 2,
            UNAVAILABLE_STORED, NOW.plusSeconds(RETRY_IN), NOW.minusSeconds(1)));

        assertThat(reportsOnBothStacks(idOf(RunHandle.ENRICHMENT, NOW))).hasSize(2).allSatisfy(report -> {

            assertThat(report.state()).isEqualTo(RunState.RUNNING);
            assertThat(report.timing().finishedAt()).isNull();
            assertThat(report.attempts().retrying()).isEqualTo(1);
            assertThat(report.attempts().highest()).isEqualTo(2);
            assertThat(report.attempts().nextRetryAt()).isEqualTo(NOW.plusSeconds(RETRY_IN));
            assertThat(report.attempts().failure()).isEqualTo(OUTAGE);
        });
    }

    @Test
    @DisplayName("should report a batch that was given up as failed with the reason, on both stacks")
    void shouldReportFailedWithTheReasonOnceTheBatchWasGivenUp() {

        queue.list(new Job("j1", JobRequest.of(EnrichmentEngine.JOB_KIND, Stubs.NAME, PAYLOAD), JobState.FAILED, SPENT,
            UNAVAILABLE_STORED, NOW, NOW.minusSeconds(1)));

        assertThat(reportsOnBothStacks(idOf(RunHandle.ENRICHMENT, NOW))).hasSize(2).allSatisfy(report -> {

            assertThat(report.state()).isEqualTo(RunState.FAILED);
            assertThat(report.batches().failed()).isEqualTo(1);
            assertThat(report.attempts().retrying()).isZero();
            assertThat(report.attempts().failure()).isEqualTo(OUTAGE);
        });
    }

    @Test
    @DisplayName("should answer 400 for a bad identifier, 404 for other work, an unknown source or an old run")
    void shouldRefuseWhatIsNotRunOfThisSource() {

        assertThat(read(GARBAGE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(read(idOf(RunHandle.EMBEDDING, NOW)).getBody()).isEqualTo(AdminError.runNotFound());
        assertThat(read(idOf(RunHandle.ENRICHMENT, NOW.minus(RETENTION).minusSeconds(1))).getStatusCode())
            .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(as(OPERATOR, reactive.progress("nope", idOf(RunHandle.ENRICHMENT, NOW))).block().getBody())
            .isEqualTo(EnrichmentAdmin.sourceNotFound());

        signedInAs(OPERATOR);
        assertThat(servlet.progress(Stubs.NAME, GARBAGE).toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(servlet.progress(Stubs.NAME, idOf(RunHandle.EMBEDDING, NOW)).toCompletableFuture().join().getBody())
            .isEqualTo(AdminError.runNotFound());
    }

    @Test
    @DisplayName("should answer 401 and 403 before looking at the identifier, on both stacks")
    void shouldRefuseCallersWithoutTheRole() {

        final String id = idOf(RunHandle.ENRICHMENT, NOW);

        assertThat(reactive.progress(Stubs.NAME, id).block().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(as(USER, reactive.progress(Stubs.NAME, GARBAGE)).block().getStatusCode())
            .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(servlet.progress(Stubs.NAME, id).toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.UNAUTHORIZED);

        signedInAs(USER);
        assertThat(servlet.progress(Stubs.NAME, GARBAGE).toCompletableFuture().join().getBody())
            .isEqualTo(AdminError.forbidden());
    }
}
