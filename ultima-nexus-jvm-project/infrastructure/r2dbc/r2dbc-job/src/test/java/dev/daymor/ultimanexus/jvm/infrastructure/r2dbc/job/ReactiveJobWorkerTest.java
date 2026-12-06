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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import io.micrometer.observation.ObservationRegistry;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobReason;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for {@link ReactiveJobWorker}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveJobWorkerTest {

    /** The instant the worker's clock is fixed at. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The declared kind. */
    private static final String KIND = "track.transcode";

    /** The per-attempt deadline of the kind. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** A deadline short enough for a test to watch it pass. */
    private static final Duration SHORT_DEADLINE = Duration.ofMillis(50);

    /** How long past the deadline a claim lasts. */
    private static final Duration GRACE = Duration.ofMinutes(1);

    /** How long a verification waits for an attempt running on another thread. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The wait the default retry schedule applies after a first failure. */
    private static final Duration FIRST_BACKOFF = Duration.ofSeconds(30);

    /** How long finished jobs are kept. */
    private static final Duration RETENTION = Duration.ofDays(7);

    /** The attempt budget of the default retry schedule. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** How long a blocking attempt parks when nothing interrupts it. */
    private static final Duration PARKED = Duration.ofSeconds(30);

    /** The failure an ordinary broken attempt reports. */
    private static final String BROKEN = "ffmpeg exited with 1";

    /** A fixture value shared by the tests. */
    private static final String JOB_ID = "job-1";

    /** A fixture value shared by the tests. */
    private static final String TRACK_KEY = "track-1";

    /** A fixture value shared by the tests. */
    private static final String FILE_PAYLOAD = "file-1";

    /** A fixture value shared by the tests. */
    private static final String TOKEN = "token-1";

    /** A fixture value shared by the tests. */
    private static final String ABANDONED_ID = "job-9";

    /** A fixture value shared by the tests. */
    private static final String ABANDONED_KEY = "track-9";

    /** A fixture value shared by the tests. */
    private static final String ABANDONED_PAYLOAD = "file-9";

    /** The claim every test's store hands out. */
    private static final JobClaim CLAIM = new JobClaim(
        new Job(JOB_ID, JobRequest.of(KIND, TRACK_KEY, FILE_PAYLOAD), JobState.RUNNING, 1, null, NOW, NOW), TOKEN);

    /** Settings that never poll on their own, so each test drives the polls. */
    private static final JobWorkerSettings SETTINGS
        = new JobWorkerSettings(Duration.ofHours(1), Duration.ofHours(1), GRACE, RETENTION, Duration.ofSeconds(5));

    /** The store the worker records through. */
    @Mock
    private ReactiveJobStorePort store;

    /** The worker a test started, stopped after it. */
    private @Nullable ReactiveJobWorker started;

    @BeforeEach
    void givenAnEmptyQueue() {

        given(store.purgeFinished(NOW.minus(RETENTION))).willReturn(StoreAnswers.noRows());
        given(store.supersedeWaiting(NOW)).willReturn(StoreAnswers.noRows());
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.noJobs());
    }

    @AfterEach
    void stopWorker() {

        if (started != null) {

            started.stop();
        }
    }

    @Test
    void shouldRecordTheJobDoneWhenTheHandlerCompletes() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.empty());
        givenClaimed(DEADLINE);
        given(store.complete(CLAIM, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).complete(CLAIM, NOW);
    }

    @Test
    void shouldScheduleTheBackoffRetryWhenTheHandlerSignalsAnError() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.error(new IllegalStateException(BROKEN)));
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW);
    }

    @Test
    void shouldGiveUpAtOnceWhenTheFailureIsNotRetryable() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.error(new NonRetryableJobException(BROKEN)));
        givenClaimed(DEADLINE);
        given(store.giveUp(CLAIM, BROKEN, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).giveUp(CLAIM, BROKEN, NOW);
    }

    @Test
    void shouldRecordTheMissedDeadlineWhenTheAttemptOutlivesIt() {

        final ReactiveJobWorker worker = startWith(SHORT_DEADLINE, job -> Mono.never());
        givenClaimed(SHORT_DEADLINE);
        final String missed = missed();
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), missed, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), missed, NOW);
    }

    @Test
    void shouldClaimNothingMoreWhenTheKindIsAtCapacity() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.never());
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW, JobReason.STOPPED.text(), NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();
        worker.poll().block();

        then(store).should().claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE));
    }

    @Test
    void shouldHandTheJobBackWhenTheWorkerStopsMidAttempt() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.never());
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW, JobReason.STOPPED.text(), NOW)).willReturn(StoreAnswers.recorded());
        worker.poll().block();

        worker.stop();

        then(store).should().retryLater(CLAIM, NOW, JobReason.STOPPED.text(), NOW);
    }

    @Test
    void shouldNeverRecordTheAttemptDoneWhenStoppingInterruptsIt() {

        final ReactiveJobWorker worker = startWith(StubReactiveHandler.blocking(KIND, DEADLINE, PARKED));
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW, JobReason.STOPPED.text(), NOW)).willReturn(StoreAnswers.recorded());
        worker.poll().block();

        worker.stop();

        then(store).should(never()).complete(CLAIM, NOW);
    }

    @Test
    void shouldRunTheAttemptOnTheBoundedJobSchedulerWhenItBlocks() {

        final AtomicReference<String> thread = new AtomicReference<>("");
        final ReactiveJobWorker worker
            = startWith(DEADLINE, job -> Mono.fromRunnable(() -> thread.set(Thread.currentThread().getName())));
        givenClaimed(DEADLINE);
        given(store.complete(CLAIM, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).complete(CLAIM, NOW);
        assertThat(thread.get()).startsWith("ultima-nexus-reactive-job");
    }

    @Test
    void shouldRecoverLapsedLeasesWhenPolling() {

        final ReactiveJobWorker worker = startWith(DEADLINE, job -> Mono.empty());
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed());

        worker.poll().block();

        then(store).should().recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW);
    }

    @Test
    void shouldTellTheHandlerWhenTheFailureIsNotRetryable() throws InterruptedException {

        final GiveUpRecorder recorder = new GiveUpRecorder(job -> Mono.error(new NonRetryableJobException(BROKEN)));
        final ReactiveJobWorker worker = startWith(recorder);
        givenClaimed(DEADLINE);
        given(store.giveUp(CLAIM, BROKEN, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        assertThat(recorder.called.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        assertThat(recorder.reasons).containsExactly(BROKEN);
        assertThat(recorder.jobs).containsExactly(CLAIM.job());
    }

    @Test
    void shouldTellTheHandlerWhenTheLastAttemptMissesItsDeadline() throws InterruptedException {

        final GiveUpRecorder recorder = new GiveUpRecorder(job -> Mono.never(), SHORT_DEADLINE);
        final ReactiveJobWorker worker = startWith(recorder);
        final JobClaim last = new JobClaim(new Job(JOB_ID, JobRequest.of(KIND, TRACK_KEY, FILE_PAYLOAD),
            JobState.RUNNING, DEFAULT_ATTEMPTS, null, NOW, NOW), TOKEN);
        given(store.claim(KIND, 1, NOW, NOW.plus(SHORT_DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed(last));
        final String missed = missed();
        given(store.giveUp(last, missed, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        assertThat(recorder.called.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        assertThat(recorder.reasons).containsExactly(missed);
    }

    @Test
    void shouldNotTellTheHandlerWhenTheFailureIsRetried() {

        final GiveUpRecorder recorder = new GiveUpRecorder(job -> Mono.error(new IllegalStateException(BROKEN)));
        final ReactiveJobWorker worker = startWith(recorder);
        givenClaimed(DEADLINE);
        given(store.retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW)).willReturn(StoreAnswers.recorded());

        worker.poll().block();

        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, NOW.plus(FIRST_BACKOFF), BROKEN, NOW);
        assertThat(recorder.reasons).isEmpty();
    }

    @Test
    void shouldTellTheHandlerWhenRecoveryGivesUpCrashedJob() {

        final GiveUpRecorder recorder = new GiveUpRecorder(job -> Mono.empty());
        final ReactiveJobWorker worker = startWith(recorder);
        final Job abandoned = new Job(ABANDONED_ID, JobRequest.of(KIND, ABANDONED_KEY, ABANDONED_PAYLOAD),
            JobState.FAILED, DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        final Job retried = new Job("job-8", JobRequest.of(KIND, "track-8", "file-8"), JobState.PENDING, 1,
            JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.recovered(abandoned, retried));
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed());

        worker.poll().block();

        assertThat(recorder.jobs).containsExactly(abandoned);
        assertThat(recorder.reasons).containsExactly(JobReason.ABANDONED.text());
    }

    @Test
    void shouldKeepPollingWhenTheGiveUpCallbackFails() {

        final GiveUpRecorder recorder = new GiveUpRecorder(job -> Mono.empty());
        recorder.failing.set(true);
        final ReactiveJobWorker worker = startWith(recorder);
        final Job abandoned = new Job(ABANDONED_ID, JobRequest.of(KIND, ABANDONED_KEY, ABANDONED_PAYLOAD),
            JobState.FAILED, DEFAULT_ATTEMPTS, JobReason.ABANDONED.text(), NOW, NOW);
        given(store.recoverExpired(KIND, DEFAULT_ATTEMPTS, NOW)).willReturn(StoreAnswers.recovered(abandoned));
        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed());

        worker.poll().block();

        then(store).should().claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE));
    }

    private ReactiveJobWorker startWith(final Duration deadline, final Function<Job, Mono<Void>> behaviour) {

        return startWith(new StubReactiveHandler(KIND, deadline, behaviour));
    }

    private ReactiveJobWorker startWith(final ReactiveJobHandler handler) {

        final ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(handler), SETTINGS,
            StoreAnswers.fixedAt(NOW), ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        started = worker;
        return worker;
    }

    private void givenClaimed(final Duration deadline) {

        given(store.claim(KIND, 1, NOW, NOW.plus(deadline).plus(GRACE))).willReturn(StoreAnswers.claimed(CLAIM));
    }

    private static String missed() {

        return "The job did not finish within " + SHORT_DEADLINE + " and was stopped.";
    }

    /** A handler of the test kind that records every give-up callback it receives. */
    private static final class GiveUpRecorder implements ReactiveJobHandler {

        /** The jobs given up, in order. */
        private final List<Job> jobs = new CopyOnWriteArrayList<>();

        /** The reasons given, in order. */
        private final List<String> reasons = new CopyOnWriteArrayList<>();

        /** Released by the first callback. */
        private final CountDownLatch called = new CountDownLatch(1);

        /** What one attempt does. */
        private final Function<Job, Mono<Void>> behaviour;

        /** The kind's per-attempt deadline. */
        private final Duration deadline;

        /** Whether the callback signals an error after recording. */
        private final AtomicBoolean failing = new AtomicBoolean();

        GiveUpRecorder(final Function<Job, Mono<Void>> behaviour) {

            this(behaviour, DEADLINE);
        }

        GiveUpRecorder(final Function<Job, Mono<Void>> behaviour, final Duration deadline) {

            this.behaviour = behaviour;
            this.deadline = deadline;
        }

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(deadline);
        }

        @Override
        public Flow.Publisher<Void> handle(final Job job) {

            return ReactorFlow.toFlow(behaviour.apply(job));
        }

        @Override
        public Flow.Publisher<Void> onGiveUp(final Job job, final String reason) {

            jobs.add(job);
            reasons.add(reason);
            called.countDown();

            if (failing.get()) {

                return ReactorFlow.toFlow(Mono.<Void>error(new IllegalStateException("callback broke")));
            }
            return ReactorFlow.toFlow(Mono.<Void>empty());
        }
    }
}
