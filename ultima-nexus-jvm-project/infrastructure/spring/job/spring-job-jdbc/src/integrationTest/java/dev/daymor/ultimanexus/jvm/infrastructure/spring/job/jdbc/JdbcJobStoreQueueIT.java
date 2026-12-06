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
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDedupeScope;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobKeyPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Testcontainers integration test proving the relational job store's
 * enqueue, supersession, status and operator transitions against a real
 * PostgreSQL database.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcJobStoreQueueIT {

    /** The dedupe key the dedupe tests enqueue under. */
    private static final String DEDUPE_KEY = "file-1";

    /** How long a claim lasts. */
    private static final Duration LEASE = Duration.ofMinutes(1);

    /** The live database the store under test runs on. */
    private static final JdbcJobStoreFixture DATABASE = new JdbcJobStoreFixture();

    /** A second subject with jobs of its own. */
    private static final String OTHER_KEY = "report-2";

    /** A subject no job was ever recorded for. */
    private static final String UNKNOWN_KEY = "report-3";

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
    void shouldReturnTheRecordedJobWhenTheSameDedupeKeyIsEnqueuedTwice() {

        final JobRequest request
            = JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON)
                .withDedupeKey(DEDUPE_KEY);

        final Job first = store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW).id())
            .isEqualTo(first.id());
    }

    @Test
    void shouldQueueTheSameDedupeKeyAgainWhenTheFirstJobFinishedUnderTheActiveScope() {

        final JobRequest request
            = JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON)
                .withDedupeKey(DEDUPE_KEY);
        final Job first
            = store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, JdbcJobStoreFixture.NOW);
        assertThat(
            store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, JdbcJobStoreFixture.NOW).id())
            .as("a waiting job still collides")
            .isEqualTo(first.id());

        final JobClaim claim
            = store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW, JdbcJobStoreFixture.NOW.plus(LEASE))
                .getFirst();
        store.complete(claim, JdbcJobStoreFixture.NOW);

        assertThat(
            store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.WHILE_ACTIVE, JdbcJobStoreFixture.NOW).id())
            .isNotEqualTo(first.id());
    }

    @Test
    void shouldKeepBlockingTheDedupeKeyWhenTheFirstJobFinishedUnderTheAlwaysScope() {

        final JobRequest request
            = JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON)
                .withDedupeKey(DEDUPE_KEY);
        final Job first = store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.complete(
            store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW, JdbcJobStoreFixture.NOW.plus(LEASE))
                .getFirst(),
            JdbcJobStoreFixture.NOW);

        assertThat(store.enqueue(request, JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW).id())
            .isEqualTo(first.id());
    }

    @Test
    void shouldNotClaimTheJobBeforeItsStartInstantWhenStartAfterIsGiven() {

        final Instant start = JdbcJobStoreFixture.NOW.plusSeconds(7200);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON)
            .withStartAfter(start), JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(
            store.claim(JdbcJobStoreFixture.KIND, 1, JdbcJobStoreFixture.NOW, JdbcJobStoreFixture.NOW.plus(LEASE)))
            .isEmpty();
        assertThat(store.claim(JdbcJobStoreFixture.KIND, 1, start, start.plus(LEASE))).hasSize(1);
    }

    @Test
    void shouldCancelTheOlderWaitingJobWhenNewerOneReplacesIt() {

        final Job older = store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, "old"),
            JobKeyPolicy.REPLACE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, "new"), JobKeyPolicy.REPLACE,
            JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(store.find(null, older.id())).get().extracting(Job::state).isEqualTo(JobState.CANCELLED);
    }

    @Test
    void shouldGiveTheFailedJobFreshAttemptsWhenRetried() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        store.giveUp(claim, JdbcJobStoreFixture.BROKEN, JdbcJobStoreFixture.NOW);

        assertThat(store.retryFailed(null, claim.job().id(), JdbcJobStoreFixture.NOW)).get()
            .extracting(Job::state, Job::attempts, Job::lastError)
            .containsExactly(JobState.PENDING, 0, null);
    }

    @Test
    void shouldListTheKeysJobsNewestFirstWhenAsked() {

        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.FIRST),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.SECOND),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(store.findByKey(null, JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY)).extracting(Job::payload)
            .containsExactly(JdbcJobStoreFixture.SECOND, JdbcJobStoreFixture.FIRST);
    }

    @Test
    void shouldReadOnlyTheNewestJobOfEachKeyInOneStatement() {

        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.FIRST),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.SECOND),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);
        store.enqueue(JobRequest.of(JdbcJobStoreFixture.KIND, OTHER_KEY, JdbcJobStoreFixture.FIRST), JobKeyPolicy.QUEUE,
            JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(store.findLatestByKeys(null, JdbcJobStoreFixture.KIND,
            List.of(JdbcJobStoreFixture.KEY, OTHER_KEY, UNKNOWN_KEY))).extracting(Job::key, Job::payload)
            .containsExactlyInAnyOrder(tuple(JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.SECOND),
                tuple(OTHER_KEY, JdbcJobStoreFixture.FIRST));
    }

    @Test
    void shouldAnswerNoJobsWithoutReadingWhenNoKeysAreAsked() {

        assertThat(store.findLatestByKeys(null, JdbcJobStoreFixture.KIND, List.of())).isEmpty();
    }

    @Test
    void shouldDeleteTheSucceededJobWhenItsRetentionHasPassed() {

        final JobClaim claim = JdbcJobStoreFixture.enqueueAndClaim(store);
        store.complete(claim, JdbcJobStoreFixture.NOW);

        assertThat(store.purgeFinished(JdbcJobStoreFixture.NOW.plusSeconds(1))).isEqualTo(1L);
    }

    @Test
    void shouldWithdrawTheWaitingJobWhenCancelled() {

        final Job job = store.enqueue(
            JobRequest.of(JdbcJobStoreFixture.KIND, JdbcJobStoreFixture.KEY, JdbcJobStoreFixture.EMPTY_JSON),
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS, JdbcJobStoreFixture.NOW);

        assertThat(store.cancel(null, job.id(), JdbcJobStoreFixture.NOW)).get()
            .extracting(Job::state)
            .isEqualTo(JobState.CANCELLED);
    }
}
