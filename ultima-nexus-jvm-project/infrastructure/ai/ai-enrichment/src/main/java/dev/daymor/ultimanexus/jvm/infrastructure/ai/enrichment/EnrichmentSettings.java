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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Duration;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;

/**
 * How the batch jobs run: the deadline of one attempt and the retry schedule.
 *
 * {@snippet :
 *
 * EnrichmentSettings settings = EnrichmentSettings.defaults();
 * }
 *
 * @param  deadline    how long one attempt may run.
 * @param  retryPolicy when a failed attempt runs again and when the job is given up.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record EnrichmentSettings(Duration deadline, JobRetryPolicy retryPolicy) {

    /** The factor each backoff grows by. */
    public static final double BACKOFF = 2.0;

    /** The default attempt deadline. */
    private static final Duration DEFAULT_DEADLINE = Duration.ofMinutes(10);

    /** The default number of attempts. */
    private static final int DEFAULT_ATTEMPTS = 3;

    /** The default delay before the second attempt. */
    private static final Duration DEFAULT_DELAY = Duration.ofMinutes(5);

    /** The default longest backoff. */
    private static final Duration DEFAULT_MAX_DELAY = Duration.ofHours(1);

    /**
     * Rejects {@code null} and non-positive components.
     *
     * @param deadline    how long one attempt may run.
     * @param retryPolicy the retry schedule.
     */
    public EnrichmentSettings {

        Objects.requireNonNull(retryPolicy, "retryPolicy");

        if (deadline.isZero() || deadline.isNegative()) {

            throw new IllegalArgumentException("deadline must be positive");
        }
    }

    /**
     * The defaults: ten minutes per attempt, three attempts, five minutes doubling up to one hour.
     *
     * {@snippet :
     *
     * EnrichmentSettings settings = EnrichmentSettings.defaults();
     * }
     *
     * @return the settings.
     */
    public static EnrichmentSettings defaults() {

        return new EnrichmentSettings(DEFAULT_DEADLINE,
            new JobRetryPolicy(DEFAULT_ATTEMPTS, DEFAULT_DELAY, BACKOFF, DEFAULT_MAX_DELAY));
    }
}
