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

import org.jspecify.annotations.Nullable;

/**
 * How hard the background work of a run has tried: the most attempts any batch needed, the batches waiting to be tried
 * again, when the next try is, and why the last try failed.
 *
 * <p>
 * A run is {@link RunState#RUNNING} while a batch waits to retry (never {@link RunState#DONE}); {@code retrying} and
 * {@code nextRetryAt} say so, and {@code failure} says why. When a batch is given up the run is {@link RunState#FAILED}
 * and {@code failure} carries the reason. A run of work that never failed has {@link #NONE}.
 * </p>
 *
 * {@snippet :
 *
 * if (progress.attempts().retrying() > 0) {
 *
 *     show(progress.attempts().nextRetryAt());
 * }
 * }
 *
 * @param  highest     the most attempts any batch has made.
 * @param  retrying    the batches that failed an attempt and wait for the next one.
 * @param  nextRetryAt when the earliest waiting batch runs again, or {@code null} when none waits.
 * @param  failure     why the latest failed attempt failed, or {@code null} when none failed.
 * @author             Malcolm Rozé
 * @see                RunProgress
 * @since              0.9.0
 */
public record RunAttempts(int highest, int retrying, @Nullable Instant nextRetryAt, @Nullable RunFailure failure) {

    /** Work that has not been tried more than once and has not failed. */
    public static final RunAttempts NONE = new RunAttempts(0, 0, null, null);

    /**
     * Canonical constructor enforcing the bounds.
     *
     * @param highest     the most attempts of a batch.
     * @param retrying    the batches waiting to retry.
     * @param nextRetryAt when the earliest of them runs again, or {@code null}.
     * @param failure     why the latest failed attempt failed, or {@code null}.
     */
    public RunAttempts {

        if (highest < 0 || retrying < 0) {

            throw new IllegalArgumentException("A run's attempts must not be negative.");
        }

        if (retrying > 0 && nextRetryAt == null) {

            throw new IllegalArgumentException("A batch that waits to retry has an instant to retry at.");
        }
    }
}
