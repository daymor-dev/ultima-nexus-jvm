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
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobWorkerSettings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for the retry notice {@link ReactiveJobWorker} gives a handler: after a failed attempt is recorded and
 * another will follow, never for a lost claim, and never at the cost of the recorded retry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveJobWorkerRetryNoticeTest {

    /** The instant every transition is stamped with. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The kind the tests run. */
    private static final String KIND = "track.stream.derive";

    /** The reason the attempts fail with. */
    private static final String BROKEN = "renderer unavailable";

    /** The wait before the first retry of the default policy. */
    private static final Instant RETRY_AT = NOW.plus(Duration.ofSeconds(30));

    /** How long finished jobs are kept. */
    private static final Duration RETENTION = Duration.ofDays(7);

    /** The attempts the default policy allows. */
    private static final int DEFAULT_ATTEMPTS = 5;

    /** How long a test waits for the worker's threads. */
    private static final long WAIT_MILLIS = 5_000L;

    /** The grace a claim's lease lasts beyond the deadline. */
    private static final Duration GRACE = Duration.ofMinutes(1);

    /** The kind's per-attempt deadline. */
    private static final Duration DEADLINE = Duration.ofSeconds(5);

    /** The claim every test's store hands out. */
    private static final JobClaim CLAIM = new JobClaim(
        new Job("job-1", JobRequest.of(KIND, "track-1", "{}"), JobState.RUNNING, 1, null, NOW, NOW), "token-1");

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
    void shouldTellTheHandlerWhenAnAttemptFailsAndAnotherFollows() throws InterruptedException {

        // Arrange
        final Recorder handler = new Recorder();
        final ReactiveJobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(StoreAnswers.recorded());

        // Act
        worker.poll().block();

        // Assert
        assertThat(handler.retried.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        assertThat(handler.reasons).containsExactly(BROKEN);
        assertThat(handler.dates).containsExactly(RETRY_AT);
        assertThat(handler.attempts).as("the failed attempt is counted").containsExactly(1);
    }

    @Test
    void shouldNotTellTheHandlerOfRetryWhoseClaimWasLost() {

        // Arrange
        final Recorder handler = new Recorder();
        final ReactiveJobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(ReactorFlow.toFlow(Mono.just(false)));

        // Act
        worker.poll().block();

        // Assert
        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, RETRY_AT, BROKEN, NOW);
        assertThat(handler.reasons).isEmpty();
    }

    @Test
    void shouldKeepTheRetryRecordedWhenTheNoticeFails() throws InterruptedException {

        // Arrange
        final Recorder handler = new Recorder();
        handler.failing.set(true);
        final ReactiveJobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(StoreAnswers.recorded());

        // Act
        worker.poll().block();

        // Assert
        assertThat(handler.retried.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, RETRY_AT, BROKEN, NOW);
    }

    private ReactiveJobWorker startWith(final ReactiveJobHandler handler) {

        final ReactiveJobWorker worker = new ReactiveJobWorker(store, List.of(handler), SETTINGS,
            StoreAnswers.fixedAt(NOW), ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        started = worker;
        return worker;
    }

    private void givenClaimedAndRetryRecorded(final Flow.Publisher<Boolean> answer) {

        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(StoreAnswers.claimed(CLAIM));
        given(store.retryLater(CLAIM, RETRY_AT, BROKEN, NOW)).willReturn(answer);
    }

    /** A handler whose every attempt fails, recording the retry notices it receives. */
    private static final class Recorder implements ReactiveJobHandler {

        /** The reasons of the notices, in order. */
        private final List<String> reasons = new CopyOnWriteArrayList<>();

        /** The retry dates of the notices, in order. */
        private final List<Instant> dates = new CopyOnWriteArrayList<>();

        /** The attempt counts of the notices, in order. */
        private final List<Integer> attempts = new CopyOnWriteArrayList<>();

        /** Released by the first notice. */
        private final CountDownLatch retried = new CountDownLatch(1);

        /** Whether the notice signals an error after recording. */
        private final AtomicBoolean failing = new AtomicBoolean();

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public Flow.Publisher<Void> handle(final Job job) {

            return ReactorFlow.toFlow(Mono.<Void>error(new IllegalStateException(BROKEN)));
        }

        @Override
        public Flow.Publisher<Void> onRetry(final Job job, final String reason, final Instant retryAt) {

            reasons.add(reason);
            dates.add(retryAt);
            attempts.add(job.attempts());
            retried.countDown();

            if (failing.get()) {

                return ReactorFlow.toFlow(Mono.<Void>error(new IllegalStateException("notice broke")));
            }
            return ReactorFlow.toFlow(Mono.<Void>empty());
        }
    }
}
