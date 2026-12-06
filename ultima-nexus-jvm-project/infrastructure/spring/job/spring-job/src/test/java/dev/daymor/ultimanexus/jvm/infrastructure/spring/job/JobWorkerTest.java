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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Consumer;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link JobWorker}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JobWorkerTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "report.render";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** A deadline short enough for a test to watch it pass. */
    private static final Duration SHORT_DEADLINE = Duration.ofMillis(50);

    /** How long past the deadline a claim lasts. */
    private static final Duration GRACE = Duration.ofMinutes(1);

    /** How long a verification waits for an attempt running on its own thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** How long a blocked handler parks before giving up on being interrupted. */
    private static final Duration PARK = Duration.ofSeconds(30);

    /** The wait the default retry schedule applies after a first failure. */
    private static final Duration FIRST_BACKOFF = Duration.ofSeconds(30);

    /** The attempt budget of the default retry schedule. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** The failure an ordinary broken attempt reports. */
    private static final String BROKEN = "renderer unavailable";

    /** A fixture value shared by the tests. */
    private static final String JOB_ID = "job-1";

    /** A fixture value shared by the tests. */
    private static final String REPORT_KEY = "report-1";

    /** A fixture value shared by the tests. */
    private static final String TOKEN = "token-1";

    /** A fixture value shared by the tests. */
    private static final String ABANDONED_ID = "job-9";

    /** A fixture value shared by the tests. */
    private static final String ABANDONED_KEY = "report-9";

    /** The claim every test's store hands out. */
    private static final JobClaim CLAIM = new JobClaim(
        new Job(JOB_ID, JobRequest.of(KIND, REPORT_KEY, "{}"), JobState.RUNNING, 1, null, NOW, NOW), TOKEN);

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1),
        GRACE, Duration.ofDays(7), Duration.ofSeconds(5));

    /** The store the worker records through. */
    @Mock
    private JobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable JobWorker started;

    @AfterEach
    void stopWorker() {

        if (started != null) {

            started.stop();
        }
    }

    @Test
    void shouldRecordTheJobDoneWhenTheHandlerReturns() {

        final JobWorker worker = startWith(DEADLINE, job -> {

            // An attempt that succeeds does nothing observable here.
        });
        givenClaimed(DEADLINE);
        given(store.complete(CLAIM, NOW)).willReturn(true);

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).complete(CLAIM, NOW);
    }

    @Test
    void shouldScheduleTheBackoffRetryWhenTheHandlerThrows() {

        final JobWorker worker = startWith(DEADLINE, job -> {

            throw new IllegalStateException(BROKEN);
        });
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW)).willReturn(true);

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW);
    }

    @Test
    void shouldGiveUpAtOnceWhenTheFailureIsNotRetryable() {

        final JobWorker worker = startWith(DEADLINE, job -> {

            throw new NonRetryableJobException(BROKEN);
        });
        givenClaimed(DEADLINE);
        given(store.giveUp(CLAIM, BROKEN, NOW)).willReturn(true);

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).giveUp(CLAIM, BROKEN, NOW);
    }

    @Test
    void shouldRecordTheMissedDeadlineWhenTheAttemptOutlivesIt() {

        final JobWorker worker = startWith(SHORT_DEADLINE, job -> LockSupport.parkNanos(PARK.toNanos()));
        givenClaimed(SHORT_DEADLINE);
        final String missed = missed();
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), missed, NOW)).willReturn(true);

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), missed, NOW);
    }

    @Test
    void shouldClaimNothingMoreWhenTheKindIsAtCapacity() {

        final JobWorker worker = startWith(DEADLINE, job -> LockSupport.parkNanos(PARK.toNanos()));
        givenClaimed(DEADLINE);

        worker.poll();
        worker.poll();

        then(store).should(times(1)).claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE));
    }

    @Test
    void shouldHandTheJobBackWhenTheWorkerStopsMidAttempt() {

        final JobWorker worker = startWith(DEADLINE, job -> LockSupport.parkNanos(PARK.toNanos()));
        givenClaimed(DEADLINE);
        worker.poll();

        worker.stop();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW, JobReason.STOPPED.text(), NOW);
    }

    @Test
    void shouldRecoverLapsedLeasesWhenPolling() {

        final JobWorker worker = startWith(DEADLINE, job -> {

            // Never claimed in this test.
        });

        worker.poll();

        then(store).should().recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW);
    }

    @Test
    void shouldTellTheHandlerWhenTheFailureIsNotRetryable() throws InterruptedException {

        final GiveUpRecorder recorder = new GiveUpRecorder(SHORT_DEADLINE, job -> {

            throw new NonRetryableJobException(BROKEN);
        });
        final JobWorker worker = startWith(recorder);
        givenClaimed(SHORT_DEADLINE);
        given(store.giveUp(CLAIM, BROKEN, NOW)).willReturn(true);

        worker.poll();

        assertThat(recorder.called.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        assertThat(recorder.reasons).containsExactly(BROKEN);
        assertThat(recorder.jobs).containsExactly(CLAIM.job());
    }

    @Test
    void shouldTellTheHandlerWhenTheLastAttemptMissesItsDeadline() throws InterruptedException {

        final GiveUpRecorder recorder
            = new GiveUpRecorder(SHORT_DEADLINE, job -> LockSupport.parkNanos(PARK.toNanos()));
        final JobWorker worker = startWith(recorder);
        final JobClaim last = new JobClaim(
            new Job(JOB_ID, JobRequest.of(KIND, REPORT_KEY, "{}"), JobState.RUNNING, DEFAULT_ATTEMPTS, null, NOW, NOW),
            TOKEN);
        given(store.claim(KIND, 1, NOW, NOW.plus(SHORT_DEADLINE).plus(GRACE))).willReturn(List.of(last));
        final String missed = missed();
        given(store.giveUp(last, missed, NOW)).willReturn(true);

        worker.poll();

        assertThat(recorder.called.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        assertThat(recorder.reasons).containsExactly(missed);
    }

    @Test
    void shouldNotTellTheHandlerWhenTheFailureIsRetried() {

        final GiveUpRecorder recorder = new GiveUpRecorder(DEADLINE, job -> {

            throw new IllegalStateException(BROKEN);
        });
        final JobWorker worker = startWith(recorder);
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW)).willReturn(true);

        worker.poll();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW);
        assertThat(recorder.reasons).isEmpty();
    }

    @Test
    void shouldTellTheHandlerWhenRecoveryGivesUpCrashedJob() {

        final GiveUpRecorder recorder = new GiveUpRecorder(DEADLINE, job -> {

            // Never claimed in this test.
        });
        final JobWorker worker = startWith(recorder);
        final Job abandoned = new Job(ABANDONED_ID, JobRequest.of(KIND, ABANDONED_KEY, "{}"), JobState.FAILED,
            DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        final Job retried = new Job("job-8", JobRequest.of(KIND, "report-8", "{}"), JobState.PENDING, 1,
            JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(List.of(abandoned, retried));

        worker.poll();

        assertThat(recorder.jobs).containsExactly(abandoned);
        assertThat(recorder.reasons).containsExactly(JobReason.ABANDONED.text());
    }

    @Test
    void shouldKeepPollingWhenTheGiveUpCallbackFails() {

        final GiveUpRecorder recorder = new GiveUpRecorder(DEADLINE, job -> {

            // Never claimed in this test.
        });
        recorder.failing.set(true);
        final JobWorker worker = startWith(recorder);
        final Job abandoned = new Job(ABANDONED_ID, JobRequest.of(KIND, ABANDONED_KEY, "{}"), JobState.FAILED,
            DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(List.of(abandoned));
        givenClaimed(DEADLINE);

        worker.poll();

        then(store).should().claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE));
    }

    @Test
    void shouldDoNothingWhenPollingStoppedWorker() {

        final JobWorker worker = new JobWorker(store, List.of(new StubHandler(DEADLINE, job -> {

            // Never run in this test.
        })), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC), ObservationRegistry.NOOP, JobTenants.none());

        worker.poll();

        then(store).shouldHaveNoInteractions();
    }

    @Test
    void shouldRefuseTheWorkerWhenTwoHandlersDeclareOneKind() {

        final List<JobHandler> twice = List.of(new StubHandler(DEADLINE, job -> {

            // Never run in this test.
        }), new StubHandler(DEADLINE, job -> {

            // Never run in this test.
        }));
        final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        assertThatThrownBy(
            () -> new JobWorker(store, twice, SETTINGS, clock, ObservationRegistry.NOOP, JobTenants.none()))
            .isInstanceOf(IllegalStateException.class);
    }

    private JobWorker startWith(final Duration deadline, final Consumer<Job> behaviour) {

        return startWith(new StubHandler(deadline, behaviour));
    }

    private JobWorker startWith(final JobHandler handler) {

        final JobWorker worker = new JobWorker(store, List.of(handler), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        started = worker;
        return worker;
    }

    private static String missed() {

        return "The job did not finish within " + SHORT_DEADLINE + " and was stopped.";
    }

    private void givenClaimed(final Duration deadline) {

        given(store.claim(KIND, 1, NOW, NOW.plus(deadline).plus(GRACE))).willReturn(List.of(CLAIM));
    }

    /**
     * A handler of the test kind running a given behaviour.
     *
     * @param deadline  the kind's per-attempt deadline.
     * @param behaviour what one attempt does.
     */
    private record StubHandler(Duration deadline, Consumer<Job> behaviour) implements JobHandler {

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(deadline);
        }

        @Override
        public void handle(final Job job) {

            behaviour.accept(job);
        }
    }

    /** A handler of the test kind that records every give-up callback it receives. */
    private static final class GiveUpRecorder implements JobHandler {

        /** The jobs given up, in order. */
        private final List<Job> jobs = new CopyOnWriteArrayList<>();

        /** The reasons given, in order. */
        private final List<String> reasons = new CopyOnWriteArrayList<>();

        /** Released by the first callback. */
        private final CountDownLatch called = new CountDownLatch(1);

        /** The kind's per-attempt deadline. */
        private final Duration deadline;

        /** What one attempt does. */
        private final Consumer<Job> behaviour;

        /** Whether the callback throws after recording. */
        private final AtomicBoolean failing = new AtomicBoolean();

        GiveUpRecorder(final Duration deadline, final Consumer<Job> behaviour) {

            this.deadline = deadline;
            this.behaviour = behaviour;
        }

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(deadline);
        }

        @Override
        public void handle(final Job job) {

            behaviour.accept(job);
        }

        @Override
        public void onGiveUp(final Job job, final String reason) {

            jobs.add(job);
            reasons.add(reason);
            called.countDown();

            if (failing.get()) {

                throw new IllegalStateException("callback broke");
            }
        }
    }
}
