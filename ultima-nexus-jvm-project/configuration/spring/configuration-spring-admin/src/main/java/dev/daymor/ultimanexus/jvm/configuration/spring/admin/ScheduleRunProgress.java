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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Instant;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunCount;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunProgress;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunState;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * Turns what a run-now request recorded into the progress of the run: going on, done, failed or not needed.
 *
 * <p>
 * A schedule's own run holds no batches of its own (a sweep queues them and {@code follows} names them), so its counts
 * are zero and what it did is the run's detail.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntity<Object> answer = ScheduleRunProgress.answer(runs, ref, handle, entry);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ScheduleRunProgress {

    /** The shared rules. */
    private final RunRoutes runs;

    /** The requests. */
    private final RunNowLog requests;

    /** The schedules. */
    private final ScheduledTaskPort schedules;

    /** Who names the work a run queued. */
    private final RunViews views;

    /**
     * Creates the follower.
     *
     * @param routes        the shared rules.
     * @param requestLog    the requests.
     * @param scheduledTask the schedules.
     * @param runViews      who names the work a run queued.
     */
    ScheduleRunProgress(
        final RunRoutes routes, final RunNowLog requestLog, final ScheduledTaskPort scheduledTask,
        final RunViews runViews) {

        this.runs = routes;
        this.requests = requestLog;
        this.schedules = scheduledTask;
        this.views = runViews;
    }

    /**
     * Describes a run that was just started.
     *
     * @param  ref         the run.
     * @param  requestedAt when it was requested.
     * @return             the answer of the start route.
     */
    RunStartedView started(final RunRef ref, final Instant requestedAt) {

        return new RunStartedView(ref,
            runs.report(ref, new RunProgress(RunState.RUNNING, RunCount.NONE, RunCount.NONE, requestedAt, null), null));
    }

    /**
     * Answers where the run of an identifier stands.
     *
     * @param  name  the schedule name of the path.
     * @param  runId the identifier of the path.
     * @return       {@code 200} with the report, {@code 400} or {@code 404}.
     */
    ResponseEntity<Object> follow(final String name, final String runId) {

        final ResponseEntity<Object> refusal = unknownSchedule(name);

        if (refusal != null) {

            return refusal;
        }
        final RunRoutes.Lookup lookup = runs.lookup(RunHandle.SCHEDULE, name, runId);

        if (lookup.isRefused()) {

            return lookup.answer();
        }
        final RunHandle handle = lookup.accepted();

        return requests.find(name, handle.startedAt())
            .map(entry -> answer(RunRef.of(handle), handle, entry))
            .orElseGet(() -> AdminResponses.error(HttpStatus.NOT_FOUND, AdminError.runNotFound()));
    }

    private @Nullable ResponseEntity<Object> unknownSchedule(final String name) {

        ResponseEntity<Object> refusal = null;

        if (schedules.schedules().stream().noneMatch(definition -> definition.name().equals(name))) {

            refusal = AdminResponses.error(HttpStatus.NOT_FOUND, AdminError.scheduleNotFound());
        }

        if (!ScheduleAdmin.acceptable(name)) {

            refusal = AdminResponses.error(HttpStatus.BAD_REQUEST, AdminError.invalidName());
        }
        return refusal;
    }

    /**
     * Answers where a requested run stands.
     *
     * @param  ref    the run.
     * @param  handle the run's handle.
     * @param  entry  what the log recorded.
     * @return        {@code 200} with the report.
     */
    private ResponseEntity<Object> answer(final RunRef ref, final RunHandle handle, final RunNowLog.Entry entry) {

        final Optional<ScheduleRun> outcome = entry.outcome();

        if (outcome == null) {

            return runs.answer(ref,
                new RunProgress(RunState.RUNNING, RunCount.NONE, RunCount.NONE, handle.startedAt(), null), null);
        }

        if (outcome.isEmpty()) {

            return runs.answer(ref, ended(RunState.FAILED, handle.startedAt(), handle.startedAt()), null);
        }
        final ScheduleRun run = outcome.get();
        final Instant end = laterOf(handle.startedAt(), run.startedAt().plus(run.duration()));

        return ResponseEntity.ok(runs.report(ref, ended(stateOf(run), handle.startedAt(), end), run.detail())
            .withFollows(views.follows(run)));
    }

    private static RunProgress ended(final RunState state, final Instant startedAt, final Instant finishedAt) {

        return new RunProgress(state, RunCount.NONE, RunCount.NONE, startedAt, finishedAt);
    }

    private static Instant laterOf(final Instant first, final Instant second) {

        if (second.isAfter(first)) {

            return second;
        }
        return first;
    }

    private static RunState stateOf(final ScheduleRun run) {

        return switch (run.outcome()) {

            case SUCCEEDED -> succeededState(run.detail());
            case SKIPPED -> RunState.NOT_NEEDED;
            case FAILED, NOT_OWNED -> RunState.FAILED;
        };
    }

    private static RunState succeededState(final @Nullable ScheduleRunDetail detail) {

        if (detail != null && detail.reason() == ScheduleRunDetail.Reason.NOTHING_PENDING) {

            return RunState.NOT_NEEDED;
        }
        return RunState.DONE;
    }
}
