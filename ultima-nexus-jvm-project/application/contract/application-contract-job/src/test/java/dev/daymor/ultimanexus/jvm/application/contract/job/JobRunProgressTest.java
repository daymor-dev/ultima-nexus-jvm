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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JobRunProgress}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobRunProgressTest {

    /** When the run started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00Z");

    /** The rows every test batch carries. */
    private static final int ROWS = 25;

    /** The seconds a finished test job stays due after it was enqueued. */
    private static final int FINISH_LAG = 60;

    /** The kind of the test jobs. */
    private static final String KIND = "ai.enrichment";

    /** The source of the test jobs. */
    private static final String SOURCE = "track-tags";

    /** A first and a second job id. */
    private static final String FIRST = "a";

    /** The second job id. */
    private static final String SECOND = "b";

    /** The seconds after the start the last test job was enqueued. */
    private static final int LATE = 5;

    /** The attempts of a job given up. */
    private static final int SPENT = 3;

    /** The batches a run counts that were all deduplicated. */
    private static final int MANY = 3;

    /** The seconds after the start of a job another run queued. */
    private static final int MUCH_LATER = 90;

    /** The payload of every test job. */
    private static final String PAYLOAD = "1|a,b";

    /** The key of a provider outage. */
    private static final String UNAVAILABLE_KEY = "ultima-nexus.run.failure.ai-provider-unavailable";

    /** What the failing job said about itself. */
    private static final String BUSY = "The AI provider is overloaded.";

    /** The last error as the stores keep it. */
    private static final String UNAVAILABLE_STORED = "[" + UNAVAILABLE_KEY + "] " + BUSY;

    /** The seconds after the start the failed batch runs again. */
    private static final int RETRY_IN = 300;

    private static Job job(final String id, final JobState state, final int attempts, final long enqueuedAfterStart) {

        return new Job(id, JobRequest.of(KIND, SOURCE, PAYLOAD), state, attempts, null,
            START.plusSeconds(enqueuedAfterStart + FINISH_LAG), START.plusSeconds(enqueuedAfterStart));
    }

    private static RunProgress read(final int batches, final Job... jobs) {

        return JobRunProgress.of(new RunHandle(RunHandle.ENRICHMENT, SOURCE, START, batches), List.of(jobs),
            job -> ROWS);
    }

    @Test
    void shouldBeQueuedWhenNoBatchHasStarted() {

        final RunProgress progress = read(2, job(FIRST, JobState.PENDING, 0, 1), job(SECOND, JobState.PENDING, 0, 1));

        assertThat(progress.state()).isEqualTo(RunState.QUEUED);
        assertThat(progress.batches().planned()).isEqualTo(2);
        assertThat(progress.rows().planned()).isEqualTo(2 * ROWS);
        assertThat(progress.finishedAt()).isNull();
    }

    @Test
    void shouldBeRunningWhenOneBatchRunsOrFinished() {

        assertThat(read(2, job(FIRST, JobState.RUNNING, 1, 1), job(SECOND, JobState.PENDING, 0, 1)).state())
            .isEqualTo(RunState.RUNNING);

        final RunProgress partly = read(2, job(FIRST, JobState.SUCCEEDED, 1, 1), job(SECOND, JobState.PENDING, 0, 1));

        assertThat(partly.state()).isEqualTo(RunState.RUNNING);
        assertThat(partly.batches().done()).isEqualTo(1);
        assertThat(partly.rows().done()).isEqualTo(ROWS);
        assertThat(partly.batches().remaining()).isEqualTo(1);
    }

    @Test
    void shouldBeRunningWhenBatchWaitsForItsRetry() {

        assertThat(read(1, job(FIRST, JobState.PENDING, 1, 1)).state()).isEqualTo(RunState.RUNNING);
    }

    @Test
    void shouldBeDoneWithTheLastFinishWhenEveryBatchSucceeded() {

        final RunProgress progress
            = read(2, job(FIRST, JobState.SUCCEEDED, 1, 1), job(SECOND, JobState.SUCCEEDED, 1, LATE));

        assertThat(progress.state()).isEqualTo(RunState.DONE);
        assertThat(progress.finishedAt()).isEqualTo(START.plusSeconds(FINISH_LAG + LATE));
        assertThat(progress.startedAt()).isEqualTo(START);
    }

    @Test
    void shouldBeFailedWhenBatchWasGivenUpOrWithdrawn() {

        final RunProgress progress
            = read(2, job(FIRST, JobState.SUCCEEDED, 1, 1), job(SECOND, JobState.FAILED, SPENT, 1));

        assertThat(progress.state()).isEqualTo(RunState.FAILED);
        assertThat(progress.batches().done()).isEqualTo(1);
        assertThat(progress.batches().failed()).isEqualTo(1);
        assertThat(read(1, job("c", JobState.CANCELLED, 0, 1)).state()).isEqualTo(RunState.FAILED);
    }

    @Test
    void shouldNotBeFailedWhileAnotherBatchIsStillToDo() {

        assertThat(read(2, job(FIRST, JobState.FAILED, SPENT, 1), job(SECOND, JobState.PENDING, 0, 1)).state())
            .isEqualTo(RunState.RUNNING);
    }

    @Test
    void shouldBeNotNeededWhenTheRunQueuedNothingOfItsOwn() {

        assertThat(read(0).state()).isEqualTo(RunState.NOT_NEEDED);
        assertThat(read(MANY).state()).as("every batch was deduplicated into an older job")
            .isEqualTo(RunState.NOT_NEEDED);
        assertThat(
            JobRunProgress
                .of(new RunHandle(RunHandle.ENRICHMENT, SOURCE, START.plus(Duration.ofHours(1)), 1),
                    List.of(job("old", JobState.PENDING, 0, 1)), job -> ROWS)
                .state())
            .isEqualTo(RunState.NOT_NEEDED);
    }

    @Test
    void shouldCountOnlyTheBatchesTheRunQueuedAndNotLaterOnes() {

        final RunProgress progress
            = read(1, job(FIRST, JobState.SUCCEEDED, 1, 1), job("later", JobState.PENDING, 0, MUCH_LATER));

        assertThat(progress.batches().planned()).isEqualTo(1);
        assertThat(progress.state()).isEqualTo(RunState.DONE);
    }

    @Test
    void shouldKeepJobWrittenByInstanceWhoseClockIsSlightlyBehind() {

        final Job skewed = new Job(FIRST, JobRequest.of(KIND, SOURCE, "1|a"), JobState.PENDING, 0, null, START,
            START.minusSeconds(2));

        assertThat(read(1, skewed).batches().planned()).isEqualTo(1);
    }

    @Test
    void shouldCountNoNegativeRows() {

        final RunProgress progress = JobRunProgress.of(new RunHandle(RunHandle.EMBEDDING, SOURCE, START, 1),
            List.of(job(FIRST, JobState.SUCCEEDED, 1, 1)), job -> -ROWS);

        assertThat(progress.rows().planned()).isZero();
    }

    private static Job failing(
        final String id, final JobState state, final int attempts, final long dueAfterStart, final String error) {

        return new Job(id, JobRequest.of(KIND, SOURCE, PAYLOAD), state, attempts, error,
            START.plusSeconds(dueAfterStart), START);
    }

    @Test
    void shouldReportTheRetryAndItsReasonWhileBatchWaitsAndStayRunning() {

        final RunProgress progress = read(2, job(FIRST, JobState.SUCCEEDED, 1, 1),
            failing(SECOND, JobState.PENDING, 2, RETRY_IN, UNAVAILABLE_STORED));

        assertThat(progress.state()).isEqualTo(RunState.RUNNING);
        assertThat(progress.attempts().highest()).isEqualTo(2);
        assertThat(progress.attempts().retrying()).isEqualTo(1);
        assertThat(progress.attempts().nextRetryAt()).isEqualTo(START.plusSeconds(RETRY_IN));
        assertThat(progress.attempts().failure()).isEqualTo(new RunFailure(UNAVAILABLE_KEY, BUSY));
    }

    @Test
    void shouldReportTheReasonOfGivenUpBatchAndBeFailedNeverDone() {

        final RunProgress progress = read(2, job(FIRST, JobState.SUCCEEDED, 1, 1),
            failing(SECOND, JobState.FAILED, SPENT, RETRY_IN, UNAVAILABLE_STORED));

        assertThat(progress.state()).isEqualTo(RunState.FAILED);
        assertThat(progress.attempts().highest()).isEqualTo(SPENT);
        assertThat(progress.attempts().retrying()).isZero();
        assertThat(progress.attempts().nextRetryAt()).isNull();
        assertThat(progress.attempts().failure()).isEqualTo(new RunFailure(UNAVAILABLE_KEY, BUSY));
    }

    @Test
    void shouldNeverExposeTheTextOfFailureThatNamedNoReason() {

        final RunProgress progress = read(1, failing(FIRST, JobState.FAILED, SPENT, RETRY_IN, "row 42 of alice broke"));

        assertThat(progress.attempts().failure()).isEqualTo(new RunFailure(RunFailure.UNKNOWN_KEY, null));
    }

    @Test
    void shouldReportNoAttemptsForWorkThatNeverFailed() {

        assertThat(read(1, job(FIRST, JobState.SUCCEEDED, 1, 1)).attempts().failure()).isNull();
        assertThat(read(1, job(FIRST, JobState.PENDING, 0, 1)).attempts()).isEqualTo(RunAttempts.NONE);
    }
}
