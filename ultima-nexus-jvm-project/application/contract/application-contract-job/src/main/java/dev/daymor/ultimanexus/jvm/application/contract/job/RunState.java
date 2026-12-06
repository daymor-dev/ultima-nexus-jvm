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

/**
 * Where a run, or the background work it queued, stands, in words every screen can show.
 *
 * <p>
 * A run starts {@link #QUEUED} or {@link #RUNNING} and ends in exactly one of {@link #DONE}, {@link #FAILED} or
 * {@link #NOT_NEEDED}; a client follows it until {@link #isTerminal()}. The same five words describe a schedule's
 * run-now, a reprocess and the queued batches of an enrichment source or an embedding collection.
 * </p>
 *
 * {@snippet :
 *
 * while (!progress.state().isTerminal()) {
 *
 *     progress = reader.read(handle);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RunProgress
 * @since  0.9.0
 */
public enum RunState {

    /** Accepted, and nothing of it has started yet. */
    QUEUED,

    /** At least one part has started or finished, and more is still to do. */
    RUNNING,

    /** Every part ended and none failed. */
    DONE,

    /** The run threw, or at least one part ended without doing its work. */
    FAILED,

    /** The run looked and found nothing to do, so nothing was queued. */
    NOT_NEEDED;

    /**
     * Tells whether the run has ended, so a client stops asking.
     *
     * {@snippet :
     *
     * boolean over = RunState.DONE.isTerminal();
     * }
     *
     * @return {@code true} for {@link #DONE}, {@link #FAILED} and {@link #NOT_NEEDED}.
     */
    public boolean isTerminal() {

        return this == DONE || this == FAILED || this == NOT_NEEDED;
    }
}
