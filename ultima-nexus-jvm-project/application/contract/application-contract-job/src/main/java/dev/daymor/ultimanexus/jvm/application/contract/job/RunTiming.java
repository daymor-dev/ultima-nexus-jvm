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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * When a run started and ended and how long it has taken.
 *
 * {@snippet :
 *
 * RunTiming timing = RunTiming.of(progress, Instant.now());
 * }
 *
 * @param  startedAt     when the run started.
 * @param  finishedAt    when it ended, {@code null} while it goes on.
 * @param  elapsedMillis the time from the start to the end, or to the read while it goes on.
 * @author               Malcolm Rozé
 * @see                  RunReport
 * @since                0.9.0
 */
public record RunTiming(Instant startedAt, @Nullable Instant finishedAt, long elapsedMillis) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param startedAt     when the run started.
     * @param finishedAt    when it ended, or {@code null}.
     * @param elapsedMillis the elapsed time.
     */
    public RunTiming {

        Objects.requireNonNull(startedAt, "startedAt");

        if (elapsedMillis < 0) {

            throw new IllegalArgumentException("The elapsed time of a run must not be negative.");
        }
    }

    /**
     * Reads the timing of a run at a moment.
     *
     * {@snippet :
     *
     * RunTiming timing = RunTiming.of(progress, Instant.now());
     * }
     *
     * @param  progress the progress.
     * @param  now      the moment of the read.
     * @return          the timing, never negative even when a clock is behind.
     */
    public static RunTiming of(final RunProgress progress, final Instant now) {

        Instant end = now;

        if (progress.finishedAt() != null) {

            end = progress.finishedAt();
        }
        return new RunTiming(progress.startedAt(), progress.finishedAt(),
            Math.max(0, Duration.between(progress.startedAt(), end).toMillis()));
    }
}
