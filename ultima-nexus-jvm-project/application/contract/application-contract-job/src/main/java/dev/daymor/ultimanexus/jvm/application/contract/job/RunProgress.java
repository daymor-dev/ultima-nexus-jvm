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

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The progress of a run: its state, the batches and rows planned, done and failed, and when it started and ended.
 *
 * <p>
 * A batch is one unit of queued work (one model call, one embedding request); rows are the items the batches carry.
 * The record holds counts and instants only, never a row, an identifier or a value of the application's data, so a
 * screen may poll it freely. A failed count is the batches (and the rows in them) that were given up, withdrawn or no
 * longer exist.
 * </p>
 *
 * {@snippet :
 *
 * RunProgress progress = JobRunProgress.of(handle, jobs, job -> 1);
 *
 * int left = progress.batches().remaining();
 * }
 *
 * @param  state      where the run stands.
 * @param  batches    the batches the run queued, finished and lost.
 * @param  rows       the rows in those batches.
 * @param  startedAt  when the run started.
 * @param  finishedAt when the run ended, {@code null} while it has not.
 * @param  attempts   how hard the work has tried: attempts, batches waiting to retry, and why one failed.
 * @author            Malcolm Rozé
 * @see               RunState
 * @see               RunHandle
 * @since             0.9.0
 */
public record RunProgress(
    RunState state, RunCount batches, RunCount rows, Instant startedAt, @Nullable Instant finishedAt,
    RunAttempts attempts) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param state      where the run stands.
     * @param batches    the batches.
     * @param rows       the rows.
     * @param startedAt  when the run started.
     * @param finishedAt when the run ended, or {@code null}.
     * @param attempts   the attempts the work took.
     */
    public RunProgress {

        Objects.requireNonNull(state, "state");

        if (attempts == null) {

            attempts = RunAttempts.NONE;
        }
        Objects.requireNonNull(batches, "batches");
        Objects.requireNonNull(rows, "rows");
        Objects.requireNonNull(startedAt, "startedAt");

        if (state.isTerminal() != (finishedAt != null)) {

            throw new IllegalArgumentException("A run has finished exactly when its state is terminal.");
        }
    }

    /**
     * Creates the progress of a run whose work never failed an attempt.
     *
     * {@snippet :
     *
     * RunProgress progress = new RunProgress(RunState.QUEUED, RunCount.NONE, RunCount.NONE, Instant.now(), null);
     * }
     *
     * @param state      where the run stands.
     * @param batches    the batches.
     * @param rows       the rows.
     * @param startedAt  when the run started.
     * @param finishedAt when the run ended, or {@code null}.
     */
    public RunProgress(
        final RunState state, final RunCount batches, final RunCount rows, final Instant startedAt,
        final @Nullable Instant finishedAt) {

        this(state, batches, rows, startedAt, finishedAt, RunAttempts.NONE);
    }

    /**
     * The progress of a run that looked and found nothing to do.
     *
     * {@snippet :
     *
     * RunProgress none = RunProgress.notNeeded(Instant.now());
     * }
     *
     * @param  at when the run looked.
     * @return    the progress, {@link RunState#NOT_NEEDED} with no work.
     */
    public static RunProgress notNeeded(final Instant at) {

        return new RunProgress(RunState.NOT_NEEDED, RunCount.NONE, RunCount.NONE, at, at);
    }
}
