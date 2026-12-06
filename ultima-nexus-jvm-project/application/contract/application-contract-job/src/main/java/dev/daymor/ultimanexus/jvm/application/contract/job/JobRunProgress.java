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
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.ToIntFunction;

import org.jspecify.annotations.Nullable;

/**
 * Works out the progress of a run from the jobs the queue holds for its work.
 *
 * <p>
 * The batches of a run are the jobs of its kind and key that were enqueued at or after the run's start, the first
 * {@link RunHandle#batches()} of them in the order they were enqueued; a clock that differs between instances by up to
 * {@link #CLOCK_SKEW} does not lose one. A batch that was deduplicated into an older job belongs to the run that
 * queued that job, so it is not counted twice. The count of rows comes from the caller, because only the handler
 * knows what a payload carries.
 * </p>
 *
 * {@snippet :
 *
 * List<Job> jobs = queue.jobs("ai.enrichment", "track-tags");
 *
 * RunProgress progress = JobRunProgress.of(handle, jobs, job -> 25);
 * }
 *
 * @author Malcolm Rozé
 * @see    RunHandle
 * @see    RunProgress
 * @since  0.9.0
 */
public final class JobRunProgress {

    /** How far an instance's clock may differ from the one that wrote the job. */
    public static final Duration CLOCK_SKEW = Duration.ofSeconds(5);

    private JobRunProgress() {

        // Not instantiable
    }

    /**
     * Counts the batches of a run by the state of their jobs.
     *
     * {@snippet :
     *
     * RunProgress progress = JobRunProgress.of(handle, queue.jobs(kind, key), job -> 1);
     * }
     *
     * @param  handle the run.
     * @param  jobs   the jobs of the run's kind and key, in any order.
     * @param  rowsOf the rows one job carries.
     * @return        the progress.
     */
    public static RunProgress of(final RunHandle handle, final Collection<Job> jobs, final ToIntFunction<Job> rowsOf) {

        Objects.requireNonNull(rowsOf, "rowsOf");
        final Instant from = handle.startedAt().minus(CLOCK_SKEW);

        final List<Job> own = jobs.stream()
            .filter(job -> !job.enqueuedAt().isBefore(from))
            .sorted(Comparator.comparing(Job::enqueuedAt).thenComparing(Job::id))
            .limit(handle.batches())
            .toList();

        if (own.isEmpty()) {

            return RunProgress.notNeeded(handle.startedAt());
        }
        return counted(handle, own, rowsOf);
    }

    private static RunProgress counted(final RunHandle handle, final List<Job> own, final ToIntFunction<Job> rowsOf) {

        int done = 0;
        int failed = 0;
        int started = 0;
        int rows = 0;
        int doneRows = 0;
        int failedRows = 0;
        Instant last = handle.startedAt();

        for (final Job job: own) {

            final int carried = Math.max(0, rowsOf.applyAsInt(job));

            rows += carried;

            if (job.state() == JobState.SUCCEEDED) {

                done++;
                doneRows += carried;
                last = later(last, job.dueAt());
            } else if (job.state() == JobState.FAILED || job.state() == JobState.CANCELLED) {

                failed++;
                failedRows += carried;
                last = later(last, job.dueAt());
            } else if (job.state() == JobState.RUNNING || job.attempts() > 0) {

                started++;
            }
        }
        return new RunProgress(stateOf(own.size(), done, failed, started), new RunCount(own.size(), done, failed),
            new RunCount(rows, doneRows, failedRows), handle.startedAt(), finishOf(own.size(), done + failed, last),
            attemptsOf(own));
    }

    private static RunAttempts attemptsOf(final List<Job> own) {

        int highest = 0;
        int retrying = 0;
        Instant nextRetryAt = null;
        Job given = null;
        Job waiting = null;

        for (final Job job: own) {

            highest = Math.max(highest, job.attempts());

            if (job.state() == JobState.FAILED) {

                given = latestDue(given, job);
            } else if (job.state() == JobState.PENDING && job.attempts() > 0) {

                retrying++;
                waiting = earliestDue(waiting, job);
                nextRetryAt = waiting.dueAt();
            }
        }
        final Job reason;

        if (given != null) {

            reason = given;
        } else {

            reason = waiting;
        }

        if (reason == null) {

            return new RunAttempts(highest, 0, null, null);
        }
        return new RunAttempts(highest, retrying, nextRetryAt, RunFailure.of(reason.lastError()));
    }

    private static Job latestDue(final @Nullable Job current, final Job candidate) {

        if (current == null || candidate.dueAt().isAfter(current.dueAt())) {

            return candidate;
        }
        return current;
    }

    private static Job earliestDue(final @Nullable Job current, final Job candidate) {

        if (current == null || candidate.dueAt().isBefore(current.dueAt())) {

            return candidate;
        }
        return current;
    }

    private static RunState stateOf(final int planned, final int done, final int failed, final int started) {

        RunState state;

        if (done + failed == planned) {

            state = RunState.DONE;

            if (failed > 0) {

                state = RunState.FAILED;
            }
        } else if (started > 0 || done + failed > 0) {

            state = RunState.RUNNING;
        } else {

            state = RunState.QUEUED;
        }
        return state;
    }

    private static @Nullable Instant finishOf(final int planned, final int ended, final Instant last) {

        if (ended == planned) {

            return last;
        }
        return null;
    }

    private static Instant later(final Instant first, final Instant second) {

        if (second.isAfter(first)) {

            return second;
        }
        return first;
    }
}
