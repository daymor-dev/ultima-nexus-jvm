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
 * How much of a unit of work was planned, finished and given up: batches, or the rows the batches carry.
 *
 * <p>
 * Always {@code done + failed <= planned}; the rest is {@link #remaining()}. A count holds numbers only, never a row or
 * an identifier of the application's data.
 * </p>
 *
 * {@snippet :
 *
 * RunCount batches = new RunCount(4, 3, 1);
 *
 * int left = batches.remaining();
 * }
 *
 * @param  planned the amount queued.
 * @param  done    the amount that finished.
 * @param  failed  the amount that ended without being done: given up, withdrawn or gone.
 * @author         Malcolm Rozé
 * @see            RunProgress
 * @since          0.9.0
 */
public record RunCount(int planned, int done, int failed) {

    /** A count of nothing. */
    public static final RunCount NONE = new RunCount(0, 0, 0);

    /**
     * Canonical constructor enforcing the bounds.
     *
     * @param planned the amount queued.
     * @param done    the amount finished.
     * @param failed  the amount that failed.
     */
    public RunCount {

        if (planned < 0 || done < 0 || failed < 0) {

            throw new IllegalArgumentException("A run's counts must not be negative.");
        }

        if (done + failed > planned) {

            throw new IllegalArgumentException("A run cannot have ended more than it planned.");
        }
    }

    /**
     * Returns what is neither done nor failed.
     *
     * {@snippet :
     *
     * int left = count.remaining();
     * }
     *
     * @return the amount still to do.
     */
    public int remaining() {

        return planned - done - failed;
    }
}
