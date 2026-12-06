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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessStarted;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminError;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunRoutes;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexObserver;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.EmbeddingIndexer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer.IndexAllowance;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Starting and following a run of an embedding collection, on the reactive and the blocking routes: what the start
 * routes name, what the progress route reports and which identifiers and callers it refuses.
 */
@DisplayName("Embedding run routes")
class EmbeddingRunRoutesTest {

    /** The seconds after the start the retry is due. */
    private static final int RETRY_IN = 300;

    /** The role the properties name. */
    private static final String ROLE = "OPERATOR";

    /** The authority of the role. */
    private static final String OPERATOR = "ROLE_OPERATOR";

    /** The authority of an ordinary user. */
    private static final String USER = "ROLE_USER";

    /** A row of the collection. */
    private static final String ROW = "a";

    /** A name no collection has. */
    private static final String MISSING = "nope";

    /** Text that is not an identifier. */
    private static final String GARBAGE = "garbage";

    /** The collection. */
    private final Stubs.Source source = new Stubs.Source();

    /** The vector store. */
    private final Stubs.Vectors vectors = new Stubs.Vectors();

    /** The queue. */
    private final KeptQueue queue = new KeptQueue();

    /** The indexer. */
    private final EmbeddingIndexer indexer
        = new EmbeddingIndexer(List.of(source), vectors, vectors, queue, () -> Mono.just(IndexAllowance.unlimited()),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), EmbeddingIndexObserver.NONE);

    /** The reactive controller. */
    private final EmbeddingAdminController reactive
        = new EmbeddingAdminController(indexer, settings(), RunFixtures.ROUTES);

    /** The blocking controller. */
    private final ServletEmbeddingAdminController blocking
        = new ServletEmbeddingAdminController(indexer, settings(), RunFixtures.ROUTES);

    private static AiEmbeddingIndexerProperties settings() {

        return new AiEmbeddingIndexerProperties(true, 0, Duration.ofMinutes(1),
            new AiEmbeddingIndexerProperties.Retry(1, Duration.ZERO, Duration.ZERO),
            new AiEmbeddingIndexerProperties.Sweep(Duration.ofMinutes(1), Duration.ZERO),
            new AdminProperties.Group(ROLE));
    }

    @AfterEach
    void clearTheCaller() {

        SecurityContextHolder.clearContext();
    }

    private static TestingAuthenticationToken caller(final String authority) {

        return new TestingAuthenticationToken("someone", "secret", authority);
    }

    private static void signedInAs(final String authority) {

        SecurityContextHolder.getContext().setAuthentication(caller(authority));
    }

    private ResponseEntity<Object> follow(final String name, final String runId) {

        signedInAs(OPERATOR);
        return blocking.progress(name, runId).toCompletableFuture().join();
    }

    private ResponseEntity<Object> followReactively(final String authority, final String name, final String runId) {

        return reactive.progress(name, runId)
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(caller(authority)))
            .block();
    }

    private String startedRun() {

        signedInAs(OPERATOR);
        final ResponseEntity<Object> started
            = blocking.reprocess(Stubs.NAME, new EmbeddingReprocessBody(List.of(ROW), null, null))
                .toCompletableFuture()
                .join();

        return ((EmbeddingReprocessStarted) started.getBody()).run().id();
    }

    @Test
    @DisplayName("should name the run a reprocess queued, on both stacks, with the batches it queued")
    void shouldNameRunOfReprocess() {

        signedInAs(OPERATOR);

        final ResponseEntity<Object> answer
            = blocking.reprocess(Stubs.NAME, new EmbeddingReprocessBody(List.of(ROW), null, null))
                .toCompletableFuture()
                .join();
        final ResponseEntity<Object> reactiveAnswer
            = reactive.reprocess(Stubs.NAME, Mono.just(new EmbeddingReprocessBody(List.of(ROW), null, null)))
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(caller(OPERATOR)))
                .block();

        assertThat(((EmbeddingReprocessStarted) answer.getBody()).run()).isEqualTo(RunFixtures.of(1));
        assertThat(((EmbeddingReprocessStarted) reactiveAnswer.getBody()).run()).isEqualTo(RunFixtures.of(1));
    }

    @Test
    @DisplayName("should follow the run from queued to done, with its rows and batches")
    void shouldFollowTheRunToItsEnd() {

        final String id = startedRun();

        assertThat(follow(Stubs.NAME, id).getBody()).isInstanceOfSatisfying(RunReport.class, report -> {

            assertThat(report.state()).isEqualTo(RunState.QUEUED);
            assertThat(report.batches().planned()).isEqualTo(1);
            assertThat(report.rows().planned()).isEqualTo(1);
            assertThat(report.run().id()).isEqualTo(id);
            assertThat(report.run().kind()).isEqualTo(RunHandle.EMBEDDING);
        });

        queue.finishAll(JobState.SUCCEEDED);

        assertThat(((RunReport) followReactively(OPERATOR, Stubs.NAME, id).getBody()).state()).isEqualTo(RunState.DONE);

        queue.finishAll(JobState.FAILED);

        assertThat(((RunReport) follow(Stubs.NAME, id).getBody()).state()).isEqualTo(RunState.FAILED);
    }

    @Test
    @DisplayName("should keep a run that waits for its retry running, with when and why, on both stacks")
    void shouldReportTheRetryAndItsReasonWhileTheBatchWaits() {

        final String id = startedRun();
        queue.waitForRetry("[ultima-nexus.run.failure.ai-provider-unavailable] The AI provider is busy.",
            Instant.EPOCH.plusSeconds(RETRY_IN));

        for (final RunReport report: List.of((RunReport) follow(Stubs.NAME, id).getBody(),
            (RunReport) followReactively(OPERATOR, Stubs.NAME, id).getBody())) {

            assertThat(report.state()).isEqualTo(RunState.RUNNING);
            assertThat(report.attempts().retrying()).isEqualTo(1);
            assertThat(report.attempts().nextRetryAt()).isEqualTo(Instant.EPOCH.plusSeconds(RETRY_IN));
            assertThat(report.attempts().failure().messageKey())
                .isEqualTo("ultima-nexus.run.failure.ai-provider-unavailable");
            assertThat(report.attempts().failure().message()).isEqualTo("The AI provider is busy.");
        }
    }

    @Test
    @DisplayName("should say not needed for a run that queued no batch")
    void shouldSayNotNeededForRunWithoutBatches() {

        signedInAs(OPERATOR);
        final String id = RunFixtures.of(0).id();

        assertThat(((RunReport) follow(Stubs.NAME, id).getBody()).state()).isEqualTo(RunState.NOT_NEEDED);
        assertThat(queue.offered()).isZero();
    }

    @Test
    @DisplayName("should answer 400 for text that is not an identifier and 404 for work or a time it does not follow")
    void shouldRefuseIdentifiersItDidNotWrite() {

        final String foreign = RunFixtures.ROUTES.ref(RunHandle.EMBEDDING, "other", Instant.EPOCH, 1).id();
        final String otherKind = RunFixtures.ROUTES.ref(RunHandle.ENRICHMENT, Stubs.NAME, Instant.EPOCH, 1).id();

        assertThat(follow(Stubs.NAME, GARBAGE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(follow(Stubs.NAME, GARBAGE).getBody()).isEqualTo(AdminError.invalidRunId());
        assertThat(follow(Stubs.NAME, foreign).getBody()).isEqualTo(AdminError.runNotFound());
        assertThat(follow(Stubs.NAME, otherKind).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(followReactively(OPERATOR, Stubs.NAME, GARBAGE).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(followReactively(OPERATOR, Stubs.NAME, foreign).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("should answer 404 for a run older than the retention")
    void shouldRefuseRunOlderThanTheRetention() {

        final RunRoutes later
            = new RunRoutes(Clock.fixed(Instant.EPOCH.plus(Duration.ofDays(2)), ZoneOffset.UTC), Duration.ofHours(1));
        final ServletEmbeddingAdminController late = new ServletEmbeddingAdminController(indexer, settings(), later);

        signedInAs(OPERATOR);

        assertThat(late.progress(Stubs.NAME, RunFixtures.of(1).id()).toCompletableFuture().join().getBody())
            .isEqualTo(AdminError.runNotFound());
    }

    @Test
    @DisplayName("should answer 404 for a collection that is not registered, before reading any identifier")
    void shouldRefuseUnknownCollection() {

        assertThat(follow(MISSING, startedRun()).getBody()).isEqualTo(EmbeddingAdminController.collectionNotFound());
        assertThat(followReactively(OPERATOR, MISSING, GARBAGE).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("should answer 401 without a caller and 403 without the role, reading nothing")
    void shouldRefuseCallersWithoutTheRole() {

        final String id = RunFixtures.of(1).id();

        assertThat(blocking.progress(Stubs.NAME, id).toCompletableFuture().join().getStatusCode())
            .isEqualTo(HttpStatus.UNAUTHORIZED);

        signedInAs(USER);

        assertThat(blocking.progress(Stubs.NAME, id).toCompletableFuture().join().getBody())
            .isEqualTo(AdminError.forbidden());
        assertThat(reactive.progress(Stubs.NAME, id).block().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(followReactively(USER, Stubs.NAME, id).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("should answer 500 with a fixed body that leaks nothing when the queue cannot be read")
    void shouldAnswerFixedErrorWhenTheQueueFails() {

        final ReactiveJobQueuePort broken = mock(ReactiveJobQueuePort.class);

        given(broken.jobs(anyString(), anyString()))
            .willReturn(ReactorFlow.toFlow(Flux.error(new IllegalStateException("jdbc:postgresql://secret-host/db"))));
        final EmbeddingIndexer failing = new EmbeddingIndexer(List.of(source), vectors, vectors, broken,
            () -> Mono.just(IndexAllowance.unlimited()), Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
            EmbeddingIndexObserver.NONE);

        final ResponseEntity<Object> answer = new EmbeddingAdminController(failing, settings(), RunFixtures.ROUTES)
            .progress(Stubs.NAME, RunFixtures.of(1).id())
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(caller(OPERATOR)))
            .block();

        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(answer.getBody()).isEqualTo(AdminError.runFailed());
    }
}
