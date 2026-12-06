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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.RunFollower;

/**
 * Names the batches an embedding sweep schedule queued, so the run-now answer and the schedule listing can point at the
 * run that follows them.
 *
 * <p>
 * It answers only for {@code ai-embedding-sweep:<collection>} schedules and only for a run whose detail counted
 * batches: a sweep that found nothing pending queued no work to follow.
 * </p>
 *
 * {@snippet :
 *
 * Optional<RunHandle> work = new EmbeddingSweepFollower().follows("ai-embedding-sweep:notes", run);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddingSweepFollower implements RunFollower {

    @Override
    public Optional<RunHandle> follows(final String schedule, final ScheduleRun run) {

        final ScheduleRunDetail detail = run.detail();

        if (!schedule.startsWith(EmbeddingSweepSchedules.PREFIX) || detail == null) {

            return Optional.empty();
        }
        final long batches = detail.counts().getOrDefault(SweepDetails.BATCHES, 0L);

        if (batches <= 0) {

            return Optional.empty();
        }
        return Optional
            .of(new RunHandle(RunHandle.EMBEDDING, schedule.substring(EmbeddingSweepSchedules.PREFIX.length()),
                run.startedAt(), (int) Math.min(batches, RunHandle.MAX_BATCHES)));
    }
}
