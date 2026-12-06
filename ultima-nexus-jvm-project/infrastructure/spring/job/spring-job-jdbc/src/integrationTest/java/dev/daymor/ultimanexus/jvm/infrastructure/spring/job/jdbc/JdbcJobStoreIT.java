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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job.jdbc;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunFailure;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Testcontainers integration test proving the relational job store's claim,
 * lease and compare-and-set transitions against a real PostgreSQL database.
 *
 * <p>
 * What a mocked client cannot show: that the claim's {@code FOR UPDATE SKIP
 * LOCKED} subquery is accepted and keeps one key's jobs one at a time, and
 * that every compare-and-set refuses a claim that is no longer current.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcJobStoreIT {

    /** The live database the store under test runs on. */
    private static final JdbcJobStoreFixture DATABASE = new JdbcJobStoreFixture();

    /** What a failed attempt said about itself. */
    private static final String SENTENCE = "The AI provider is overloaded or unavailable.";

    /** The reason key a failed attempt names. */
    private static final String REASON_KEY = "ultima-nexus.run.failure.ai-provider-unavailable";

    /** The wait before a retried job is due again. */
    private static final Duration BACKOFF = Duration.ofSeconds(30);

    /** The payload of a job for another key. */
    private static final String OTHER = "other";

    /** How many jobs the ordering test enqueues, and so claims at most. */
    private static final int ENQUEUED = 3;

    /** The attempt budget recovery gives up at. */
    private static final int MAX_ATTEMPTS = 2;

    /** The store under test, emptied before each test. */
    private JdbcJobStore store;

    @BeforeAll
    static void startDatabase() {

        DATABASE.start();
    }

    @AfterAll
    static void stopDatabase() {

        DATABASE.stop();
    }

    @BeforeEach
    void emptyTheQueue() {

        store = DATABASE.emptyStore();
    }

    @Test
    void shouldClaimTheDueJobOnceWhenTwoClaimsCompete() {

        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE));

        assertThat(store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE))).isEmpty();
    }

    @Test
    void shouldRunTheKeysJobsInTurnWhenSeveralAreDue() {

        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.FIRST),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.SECOND),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, "report-2", OTHER), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        final List<JobClaim> claimed = store.claim(JdbcJobStoreFixture.KIND, ENQUEUED, JdbcJobStoreFixture.NOW,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE));

        assertThat(claimed).extracting(claim -> claim.job().payload())
            .containsExactlyInAnyOrder(JdbcJobStoreFixture.FIRST, OTHER);
    }

    @Test
    void shouldCountTheJobsByStateWhenSomeArePendingRunningAndDone() {

        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.FIRST),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, "report-3", OTHER), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        final JobClaim claim
            = store
                .claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW,
                    JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE))
                .getFirst();
        store.complete(claim, JdbcJobStoreFixture.NOW);

        assertThat(DATABASE.statistics().countByState()).containsOnly(Map.entry(JobState.PENDING, 1L),
            Map.entry(JobState.SUCCEEDED, 1L));
    }

    @Test
    void shouldRecordTheJobDoneWhenTheClaimIsCurrent() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);

        store.complete(claim, JdbcJobStoreFixture.NOW);

        assertThat(store.find(null, claim.job().id())).get().extracting(Job::state).isEqualTo(JobState.SUCCEEDED);
    }

    @Test
    void shouldRefuseTheResultWhenTheClaimIsNoLongerCurrent() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        final JobClaim stale = new JobClaim(claim.job(), "another-claim");

        assertThat(store.complete(stale, JdbcJobStoreFixture.NOW)).isFalse();
    }

    @Test
    void shouldKeepTheRetryWaitingUntilItsBackoffHasPassed() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        store.retryLater(claim, JdbcJobStoreFixture.NOW.plus(BACKOFF), JdbcJobStoreFixture.BROKEN,
            JdbcJobStoreFixture.NOW);

        assertThat(store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE))).isEmpty();
    }

    @Test
    void shouldKeepTheReasonOfFailedAttemptSoRunsCanReportIt() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        final String reason = JobFailures.describe(new ReasonedJobException(REASON_KEY, SENTENCE, null));

        store.retryLater(claim, JdbcJobStoreFixture.NOW.plus(BACKOFF), reason, JdbcJobStoreFixture.NOW);

        final List<JobClaim> again = store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW.plus(BACKOFF),
            JdbcJobStoreFixture.NOW.plus(BACKOFF).plus(JdbcJobStoreFixture.LEASE));

        assertThat(again).hasSize(1);
        assertThat(RunFailure.of(again.getFirst().job().lastError())).isEqualTo(new RunFailure(REASON_KEY, SENTENCE));
    }

    @Test
    void shouldClaimTheRetryAgainWhenItsBackoffHasPassed() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        store.retryLater(claim, JdbcJobStoreFixture.NOW.plus(BACKOFF), JdbcJobStoreFixture.BROKEN,
            JdbcJobStoreFixture.NOW);

        final List<JobClaim> again = store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW.plus(BACKOFF),
            JdbcJobStoreFixture.NOW.plus(BACKOFF).plus(JdbcJobStoreFixture.LEASE));

        assertThat(again).extracting(retried -> retried.job().attempts()).containsExactly(2);
    }

    @Test
    void shouldHandTheJobBackWhenItsLeaseHasLapsed() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);

        store.recoverExpired(JdbcJobStoreFixture.KIND, MAX_ATTEMPTS,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE).plusSeconds(1));

        assertThat(store.find(null, claim.job().id())).get().extracting(Job::state).isEqualTo(JobState.PENDING);
    }

    @Test
    void shouldGiveTheJobUpWhenItsLeaseLapsesWithNoAttemptLeft() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);

        final List<Job> recovered = store.recoverExpired(JdbcJobStoreFixture.KIND, 1,
            JdbcJobStoreFixture.NOW.plus(JdbcJobStoreFixture.LEASE).plusSeconds(1));

        assertThat(recovered).extracting(Job::id, Job::state, Job::lastError)
            .containsExactly(tuple(claim.job().id(), JobState.FAILED, JobReason.ABANDONED.text()));
        assertThat(store.find(null, claim.job().id())).get().extracting(Job::state).isEqualTo(JobState.FAILED);
    }
}
