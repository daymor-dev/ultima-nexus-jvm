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

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * Shows a schedule's run as an operator sees it, with the reference to the background work it queued.
 *
 * {@snippet :
 *
 * RunView view = new RunViews(false, List.of()).view(run);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RunViews {

    /** Whether a failed run's message is returned. */
    private final boolean exposeFailures;

    /** Who names the work a run queued. */
    private final List<RunFollower> followers;

    /**
     * Creates the views.
     *
     * @param exposeFailureMessages whether a failed run's message is returned.
     * @param owners                who names the work a schedule's run queued.
     */
    RunViews(final boolean exposeFailureMessages, final List<RunFollower> owners) {

        this.exposeFailures = exposeFailureMessages;
        this.followers = List.copyOf(owners);
    }

    RunView view(final ScheduleRun run) {

        return view(run, null);
    }

    RunView view(final ScheduleRun run, final @Nullable RunRef ref) {

        final @Nullable String message = Optional.ofNullable(run.failureMessage())
            .filter(text -> exposeFailures && run.outcome() == ScheduleOutcome.FAILED)
            .orElse(null);

        final @Nullable ScheduleRunDetail reported = run.detail();
        final @Nullable RunDetailView detail;

        if (reported == null) {

            detail = null;
        } else {

            detail = RunDetailView.of(reported);
        }
        return new RunView(run.outcome().name(), run.startedAt().toString(), run.duration().toMillis(), message, detail,
            ref, follows(run));
    }

    RunResult completed(final ScheduleRun finished, final RunRef ref) {

        final RunView shown = view(finished);

        return new RunResult(RunResult.Status.COMPLETED, new RunView(shown.outcome(), shown.startedAt(),
            shown.durationMillis(), shown.failure(), shown.detail(), ref, shown.follows()), ref, null);
    }

    /**
     * Names the work a run queued.
     *
     * @param  run the run that ended.
     * @return     the run to follow, {@code null} when no follower names work for it.
     */
    @Nullable
    RunRef follows(final ScheduleRun run) {

        return followers.stream()
            .map(follower -> follower.follows(run.scheduleName(), run))
            .flatMap(Optional::stream)
            .findFirst()
            .map(RunRef::of)
            .orElse(null);
    }
}
