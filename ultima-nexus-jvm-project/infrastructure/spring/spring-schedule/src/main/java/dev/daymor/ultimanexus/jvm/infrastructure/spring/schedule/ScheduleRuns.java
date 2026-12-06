/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.schedule;

import java.time.Duration;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRun;

/**
 * Waits, with a bound, for a run that is delivered as a stage.
 *
 * {@snippet :
 *
 * ScheduleRun run = ScheduleRuns.await(task.runNow(), Duration.ofMinutes(10));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ScheduleRuns {

    private ScheduleRuns() {

        // Not instantiable
    }

    /**
     * Returns the run once the stage completes, waiting no longer than {@code limit}.
     *
     * @param  run                   the stage of the run.
     * @param  limit                 the longest to wait.
     * @return                       the finished run.
     * @throws IllegalStateException when the wait is interrupted, times out, or the run's stage fails.
     */
    static ScheduleRun await(final CompletionStage<ScheduleRun> run, final Duration limit) {

        try {

            return run.toCompletableFuture().get(limit.toMillis(), TimeUnit.MILLISECONDS);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for a scheduled run.", interrupted);
        } catch (final ExecutionException | TimeoutException failure) {

            throw new IllegalStateException("A scheduled run did not end.", failure);
        }
    }
}
