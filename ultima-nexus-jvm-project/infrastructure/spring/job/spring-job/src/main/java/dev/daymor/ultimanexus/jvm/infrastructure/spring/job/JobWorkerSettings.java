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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;

/**
 * How a background-job worker polls, leases and lets go.
 *
 * <p>
 * The values whose right setting differs per deployment, as opposed to the
 * per-kind values a handler declares. The lease of a claim is the kind's
 * deadline plus {@code leaseGrace}: the worker stops an attempt at its
 * deadline, so the grace is the margin that guarantees a live worker has let
 * go of a job before another one may take it over.
 * </p>
 *
 * {@snippet :
 *
 * JobWorkerSettings settings = new JobWorkerSettings(Duration.ofSeconds(2), Duration.ofSeconds(5),
 *     Duration.ofMinutes(1), Duration.ofDays(7), Duration.ofSeconds(10));
 * }
 *
 * @param  pollInterval  the pause between two polls of the queue.
 * @param  startDelay    how long after startup the first poll runs.
 * @param  leaseGrace    how long past a kind's deadline a claim lasts.
 * @param  retention     how long a succeeded or cancelled job is kept.
 * @param  shutdownGrace how long a stopping worker waits to hand its running
 *                       jobs back.
 * @author               Malcolm Rozé
 * @see                  JobWorker
 * @since                0.9.0
 */
public record JobWorkerSettings(
    Duration pollInterval, Duration startDelay, Duration leaseGrace, Duration retention, Duration shutdownGrace) {

    /**
     * Canonical constructor enforcing usable durations.
     *
     * @param pollInterval  the pause between polls.
     * @param startDelay    the delay before the first poll.
     * @param leaseGrace    the lease margin past a deadline.
     * @param retention     how long a finished job is kept.
     * @param shutdownGrace how long a stopping worker waits.
     */
    public JobWorkerSettings {

        requirePositive(pollInterval, "pollInterval");
        requirePositive(leaseGrace, "leaseGrace");
        requirePositive(retention, "retention");
        requirePositive(shutdownGrace, "shutdownGrace");

        if (Objects.requireNonNull(startDelay, "startDelay").isNegative()) {

            throw new IllegalArgumentException("startDelay must not be negative");
        }
    }

    /**
     * Returns when a claim made now for a kind lapses.
     *
     * {@snippet :
     *
     * Instant leaseUntil = settings.leaseUntil(definition, Instant.now());
     * }
     *
     * @param  definition the kind being claimed.
     * @param  now        the current instant.
     * @return            the kind's deadline plus the grace, from now.
     */
    public Instant leaseUntil(final JobDefinition definition, final Instant now) {

        return now.plus(definition.deadline()).plus(leaseGrace);
    }

    private static void requirePositive(final Duration value, final String name) {

        if (Objects.requireNonNull(value, name).isNegative() || value.isZero()) {

            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
