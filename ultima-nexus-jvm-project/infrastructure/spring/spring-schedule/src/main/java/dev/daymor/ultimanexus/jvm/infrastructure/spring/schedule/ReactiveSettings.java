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
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;

/**
 * How a publisher run acts as the configured principal and how long it may take.
 *
 * <p>
 * The timeout, plus a short grace, is also the longest {@link SpringScheduledTaskAdapter#runNow(String)} waits for a
 * publisher task, so no wait on a run is unbounded.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSettings settings = new ReactiveSettings(ReactiveInboundPrincipalBinder.noop(), Duration.ofMinutes(5));
 * }
 *
 * @param  binder     carries the principal into a publisher run.
 * @param  runTimeout the longest a publisher run may take before its subscription is cancelled.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record ReactiveSettings(ReactiveInboundPrincipalBinder binder, Duration runTimeout) {

    /** The run timeout when none is configured. */
    public static final Duration DEFAULT_RUN_TIMEOUT = Duration.ofMinutes(10);

    /** The wait a caller adds to the run timeout. */
    private static final Duration AWAIT_GRACE = Duration.ofSeconds(5);

    /**
     * Creates the settings, refusing a missing binder and a non-positive timeout.
     *
     * @param binder     carries the principal into a publisher run.
     * @param runTimeout the longest a publisher run may take.
     */
    public ReactiveSettings {

        Objects.requireNonNull(binder, "binder");
        Objects.requireNonNull(runTimeout, "runTimeout");

        if (runTimeout.isZero() || runTimeout.isNegative()) {

            throw new IllegalArgumentException("The run timeout must be positive.");
        }
    }

    /**
     * Returns the longest a caller waits for a run: its timeout plus a short grace, so the run's own timeout expires
     * and records its failure before the wait gives up.
     *
     * @return the wait limit.
     */
    public Duration awaitLimit() {

        return runTimeout.plus(AWAIT_GRACE);
    }

    /**
     * Returns the settings of an application with no reactive security runtime.
     *
     * @return a no-op binder and the default timeout.
     */
    public static ReactiveSettings defaults() {

        return new ReactiveSettings(ReactiveInboundPrincipalBinder.noop(), DEFAULT_RUN_TIMEOUT);
    }
}
