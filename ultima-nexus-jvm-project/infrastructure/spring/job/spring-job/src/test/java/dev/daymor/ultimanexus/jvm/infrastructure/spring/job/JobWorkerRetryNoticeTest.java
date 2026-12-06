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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.timeout;

/**
 * Unit tests for the retry notice {@link JobWorker} gives a handler: after a failed attempt is recorded and another
 * will follow, never for a lost claim, and never at the cost of the recorded retry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JobWorkerRetryNoticeTest {

    /** The instant every transition is stamped with. */
    private static final Instant NOW = Instant.ofEpochSecond(1_770_000_000L);

    /** The kind the tests run. */
    private static final String KIND = "track.stream.derive";

    /** The reason the attempts fail with. */
    private static final String BROKEN = "renderer unavailable";

    /** The wait before the first retry of the default policy. */
    private static final Instant RETRY_AT = NOW.plus(Duration.ofSeconds(30));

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
    void shouldTellTheHandlerWhenAnAttemptFailsAndAnotherFollows() throws InterruptedException {

        // Arrange
        final Recorder handler = new Recorder();
        final JobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(true);

        // Act
        worker.poll();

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
        final JobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(false);

        // Act
        worker.poll();

        // Assert
        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, RETRY_AT, BROKEN, NOW);
        assertThat(handler.reasons).isEmpty();
    }

    @Test
    void shouldKeepTheRetryRecordedWhenTheNoticeFails() throws InterruptedException {

        // Arrange
        final Recorder handler = new Recorder();
        handler.failing.set(true);
        final JobWorker worker = startWith(handler);
        givenClaimedAndRetryRecorded(true);

        // Act
        worker.poll();

        // Assert
        assertThat(handler.retried.await(WAIT_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        then(store).should(timeout(WAIT_MILLIS)).retryLater(CLAIM, RETRY_AT, BROKEN, NOW);
    }

    private JobWorker startWith(final JobHandler handler) {

        final JobWorker worker = new JobWorker(store, List.of(handler), SETTINGS, Clock.fixed(NOW, ZoneOffset.UTC),
            ObservationRegistry.NOOP, JobTenants.none());
        worker.start();
        started = worker;
        return worker;
    }

    private void givenClaimedAndRetryRecorded(final boolean recorded) {

        given(store.claim(KIND, 1, NOW, NOW.plus(DEADLINE).plus(GRACE))).willReturn(List.of(CLAIM));
        given(store.retryLater(CLAIM, RETRY_AT, BROKEN, NOW)).willReturn(recorded);
    }

    /** A handler whose every attempt fails, recording the retry notices it receives. */
    private static final class Recorder implements JobHandler {

        /** The reasons of the notices, in order. */
        private final List<String> reasons = new CopyOnWriteArrayList<>();

        /** The retry dates of the notices, in order. */
        private final List<Instant> dates = new CopyOnWriteArrayList<>();

        /** The attempt counts of the notices, in order. */
        private final List<Integer> attempts = new CopyOnWriteArrayList<>();

        /** Released by the first notice. */
        private final CountDownLatch retried = new CountDownLatch(1);

        /** Whether the notice throws after recording. */
        private final AtomicBoolean failing = new AtomicBoolean();

        @Override
        public JobDefinition definition() {

            return JobDefinition.of(KIND).withDeadline(DEADLINE);
        }

        @Override
        public void handle(final Job job) {

            throw new IllegalStateException(BROKEN);
        }

        @Override
        public void onRetry(final Job job, final String reason, final Instant retryAt) {

            reasons.add(reason);
            dates.add(retryAt);
            attempts.add(job.attempts());
            retried.countDown();

            if (failing.get()) {

                throw new IllegalStateException("notice broke");
            }
        }
    }
}
