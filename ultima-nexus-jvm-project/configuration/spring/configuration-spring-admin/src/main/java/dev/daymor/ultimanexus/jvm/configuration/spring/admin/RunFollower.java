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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

/**
 * Tells the schedule routes that a schedule's run queued background work, so the answer can name the run that follows
 * that work to its end.
 *
 * <p>
 * A sweep schedule finishes in milliseconds by queueing batches that a worker runs later; the schedule's own run is
 * done while the work is not. A module that owns such a schedule registers a follower as a bean, and the run-now
 * answer and the schedule listing then carry the {@code follows} reference of the work the run queued, which the
 * client follows through the route of its kind. A follower answers only for the schedules it owns and only for a run
 * that queued something.
 * </p>
 *
 * {@snippet :
 *
 * RunFollower follower
 *     = (schedule, run) -> Optional.of(new RunHandle(RunHandle.ENRICHMENT, "track-tags", run.startedAt(), 3));
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleAdmin
 * @since  0.9.0
 */
@FunctionalInterface
public interface RunFollower {

    /**
     * Names the work a schedule's run queued.
     *
     * {@snippet :
     *
     * Optional<RunHandle> work = follower.follows("ai-enrichment-sweep:track-tags", run);
     * }
     *
     * @param  schedule the name of the schedule that ran.
     * @param  run      the run, with the detail it reported.
     * @return          the handle of the queued work, empty when this follower does not own the schedule or the run
     *                  queued nothing.
     */
    Optional<RunHandle> follows(String schedule, ScheduleRun run);
}
