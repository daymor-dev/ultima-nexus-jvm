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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.job;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunFailure;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Testcontainers integration test proving the reactive job store runs the
 * shared transitions against a real PostgreSQL database over R2DBC.
 *
 * <p>
 * What a mocked client cannot show: that the named statements the relational
 * store also runs are accepted by the R2DBC driver — typed null binds, the
 * {@code FOR UPDATE SKIP LOCKED} claim returning rows — and that the
 * compare-and-set refuses a claim that is no longer current.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
class R2dbcJobStoreIT {

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:alpine");

    /** The kind every job belongs to. */
    private static final String KIND = "track.transcode";

    /** What a failed attempt said about itself. */
    private static final String SENTENCE = "The AI provider is overloaded or unavailable.";

    /** The reason key a failed attempt names. */
    private static final String REASON_KEY = "ultima-nexus.run.failure.ai-provider-unavailable";

    /** The subject most jobs are about. */
    private static final String KEY = "track-1";

    /** The payload of the older of two jobs. */
    private static final String FIRST = "file-1";

    /** The payload of the newer of two jobs. */
    private static final String SECOND = "file-2";

    /** The instant every transition starts from, truncated to what a timestamp column keeps. */
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.MICROS);

    /** How long a claim lasts. */
    private static final Duration LEASE = Duration.ofMinutes(22);

    /** How long a blocking read of a publisher may take. */
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(10);

    /** The store under test, over the live container. */
    private R2dbcJobStore store;

    /** The statistics under test, over the same container. */
    private R2dbcJobStats stats;

    @BeforeAll
    static void startContainer() {

        POSTGRES.start();
    }

    @AfterAll
    static void stopContainer() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        final ConnectionFactory connectionFactory = ConnectionFactories.get("r2dbc:postgresql://"
            + POSTGRES.getUsername()
            + ":"
            + POSTGRES.getPassword()
            + "@"
            + POSTGRES.getHost()
            + ":"
            + POSTGRES.getFirstMappedPort()
            + "/"
            + POSTGRES.getDatabaseName());
        new ReactiveJobSchemaInitializer(connectionFactory).afterSingletonsInstantiated();
        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        client.sql("DELETE FROM background_job").fetch().rowsUpdated().block(READ_TIMEOUT);
        store = new R2dbcJobStore(client);
        stats = new R2dbcJobStats(client);
    }

    @Test
    void shouldReturnTheRecordedJobWhenTheSameDedupeKeyIsEnqueuedTwice() {

        final JobRequest request = JobRequest.of(KIND, KEY, FIRST).withDedupeKey(FIRST);
        final Job first = one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));

        assertThat(one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW)).id())
            .isEqualTo(first.id());
    }

    @Test
    void shouldQueueTheSameDedupeKeyAgainWhenTheFirstJobFinishedUnderTheActiveScope() {

        final JobRequest request = JobRequest.of(KIND, KEY, FIRST).withDedupeKey(FIRST);
        final Job first = one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, NOW));
        assertThat(one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, NOW)).id())
            .as("a waiting job still collides")
            .isEqualTo(first.id());

        final JobClaim claim = all(store.claim(KIND, 1, NOW, NOW.plus(LEASE))).getFirst();
        one(store.complete(claim, NOW));

        assertThat(one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, NOW)).id())
            .isNotEqualTo(first.id());
    }

    @Test
    void shouldKeepBlockingTheDedupeKeyWhenTheFirstJobFinishedUnderTheAlwaysScope() {

        final JobRequest request = JobRequest.of(KIND, KEY, FIRST).withDedupeKey(FIRST);
        final Job first = one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));
        one(store.complete(all(store.claim(KIND, 1, NOW, NOW.plus(LEASE))).getFirst(), NOW));

        assertThat(one(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW)).id())
            .isEqualTo(first.id());
    }

    @Test
    void shouldNotClaimTheJobBeforeItsStartInstantWhenStartAfterIsGiven() {

        final Instant start = NOW.plus(Duration.ofHours(2));
        one(store.enqueue(JobRequest.of(KIND, KEY, FIRST).withStartAfter(start), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, NOW));

        assertThat(all(store.claim(KIND, 1, NOW, NOW.plus(LEASE)))).isEmpty();
        assertThat(all(store.claim(KIND, 1, start, start.plus(LEASE)))).hasSize(1);
    }

    @Test
    void shouldRunTheKeysJobsInTurnWhenSeveralAreDue() {

        one(store.enqueue(JobRequest.of(KIND, KEY, FIRST), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));
        one(store.enqueue(JobRequest.of(KIND, KEY, SECOND), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));

        assertThat(all(store.claim(KIND, 2, NOW, NOW.plus(LEASE)))).extracting(claim -> claim.job().payload())
            .containsExactly(FIRST);
    }

    @Test
    void shouldRecordTheJobDoneWhenTheClaimIsCurrent() {

        final JobClaim claim = enqueueAndClaim();

        assertThat(one(store.complete(claim, NOW))).isTrue();
    }

    @Test
    void shouldKeepTheReasonOfFailedAttemptSoRunsCanReportIt() {

        final JobClaim claim = enqueueAndClaim();
        final String reason = JobFailures.describe(new ReasonedJobException(REASON_KEY, SENTENCE, null));

        one(store.retryLater(claim, NOW.plusSeconds(1), reason, NOW));

        final Job waiting = one(store.find(null, claim.job().id()));

        assertThat(waiting.state()).isEqualTo(JobState.PENDING);
        assertThat(RunFailure.of(waiting.lastError())).isEqualTo(new RunFailure(REASON_KEY, SENTENCE));
    }

    @Test
    void shouldRefuseTheResultWhenTheClaimIsNoLongerCurrent() {

        final JobClaim claim = enqueueAndClaim();

        assertThat(one(store.giveUp(new JobClaim(claim.job(), "another-claim"), FIRST, NOW))).isFalse();
    }

    @Test
    void shouldHandTheJobBackWhenItsLeaseHasLapsed() {

        final JobClaim claim = enqueueAndClaim();
        final List<Job> recovered = all(store.recoverExpired(KIND, 2, NOW.plus(LEASE).plusSeconds(1)));

        assertThat(recovered).extracting(Job::state).containsExactly(JobState.PENDING);
        assertThat(one(store.find(null, claim.job().id()))).extracting(Job::state, Job::attempts)
            .containsExactly(JobState.PENDING, 1);
    }

    @Test
    void shouldReturnTheJobAsFailedWhenItsLeaseLapsesWithNoAttemptLeft() {

        final JobClaim claim = enqueueAndClaim();

        final List<Job> recovered = all(store.recoverExpired(KIND, 1, NOW.plus(LEASE).plusSeconds(1)));

        assertThat(recovered).extracting(Job::id, Job::state, Job::lastError)
            .containsExactly(tuple(claim.job().id(), JobState.FAILED, JobReason.ABANDONED.text()));
    }

    @Test
    void shouldCancelTheOlderWaitingJobWhenNewerOneReplacesIt() {

        final Job older
            = one(store.enqueue(JobRequest.of(KIND, KEY, FIRST), JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW));
        one(store.enqueue(JobRequest.of(KIND, KEY, SECOND), JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, NOW));

        assertThat(one(store.find(null, older.id())).state()).isEqualTo(JobState.CANCELLED);
    }

    @Test
    void shouldGiveTheFailedJobFreshAttemptsWhenRetried() {

        final JobClaim claim = enqueueAndClaim();
        one(store.giveUp(claim, FIRST, NOW));

        assertThat(one(store.retryFailed(null, claim.job().id(), NOW))).extracting(Job::state, Job::attempts)
            .containsExactly(JobState.PENDING, 0);
    }

    @Test
    void shouldDeleteTheSucceededJobWhenItsRetentionHasPassed() {

        final JobClaim claim = enqueueAndClaim();
        one(store.complete(claim, NOW));

        assertThat(one(store.purgeFinished(NOW.plusSeconds(1)))).isEqualTo(1L);
    }

    @Test
    void shouldCountTheJobsByStateWhenSomeArePendingAndDone() {

        one(store.enqueue(JobRequest.of(KIND, KEY, FIRST), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));
        one(store.enqueue(JobRequest.of(KIND, "report-2", SECOND), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));
        one(store.complete(all(store.claim(KIND, 1, NOW, NOW.plus(LEASE))).getFirst(), NOW));

        assertThat(one(stats.countByState())).containsOnly(Map.entry(JobState.PENDING, 1L),
            Map.entry(JobState.SUCCEEDED, 1L));
    }

    @Test
    void shouldWithdrawTheWaitingJobWhenCancelled() {

        final Job job
            = one(store.enqueue(JobRequest.of(KIND, KEY, FIRST), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));

        assertThat(one(store.cancel(null, job.id(), NOW)).state()).isEqualTo(JobState.CANCELLED);
    }

    private JobClaim enqueueAndClaim() {

        one(store.enqueue(JobRequest.of(KIND, KEY, FIRST), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, NOW));
        return all(store.claim(KIND, 1, NOW, NOW.plus(LEASE))).getFirst();
    }

    private static <T> T one(final Flow.Publisher<T> publisher) {

        return Mono.from(ReactorFlow.toFlux(publisher)).blockOptional(READ_TIMEOUT).orElseThrow();
    }

    private static <T> List<T> all(final Flow.Publisher<T> publisher) {

        return Flux.from(ReactorFlow.toFlux(publisher)).collectList().blockOptional(READ_TIMEOUT).orElseThrow();
    }
}
