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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Duration;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;

/**
 * How the batch jobs of the indexer run: the deadline of one attempt and the retry schedule.
 *
 * {@snippet :
 *
 * EmbeddingIndexSettings settings = EmbeddingIndexSettings.defaults();
 * }
 *
 * @param  deadline    how long one batch attempt may run.
 * @param  retryPolicy the retry schedule of a batch job.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public record EmbeddingIndexSettings(Duration deadline, JobRetryPolicy retryPolicy) {

    /** How fast the backoff grows. */
    public static final double BACKOFF = 2.0;

    /** The default deadline. */
    private static final Duration DEFAULT_DEADLINE = Duration.ofMinutes(5);

    /** The default attempts. */
    private static final int DEFAULT_ATTEMPTS = 3;

    /** The default first backoff. */
    private static final Duration DEFAULT_DELAY = Duration.ofMinutes(5);

    /** The default longest backoff. */
    private static final Duration DEFAULT_MAX_DELAY = Duration.ofHours(1);

    /**
     * Validates the settings.
     *
     * @param deadline    the attempt deadline, positive.
     * @param retryPolicy the retry schedule.
     */
    public EmbeddingIndexSettings {

        Objects.requireNonNull(deadline, "deadline");
        Objects.requireNonNull(retryPolicy, "retryPolicy");

        if (deadline.isZero() || deadline.isNegative()) {

            throw new IllegalArgumentException("deadline must be positive");
        }
    }

    /**
     * The defaults: five minutes per attempt, three attempts, five minutes doubling up to one hour.
     *
     * {@snippet :
     *
     * EmbeddingIndexSettings settings = EmbeddingIndexSettings.defaults();
     * }
     *
     * @return the settings.
     */
    public static EmbeddingIndexSettings defaults() {

        return new EmbeddingIndexSettings(DEFAULT_DEADLINE,
            new JobRetryPolicy(DEFAULT_ATTEMPTS, DEFAULT_DELAY, BACKOFF, DEFAULT_MAX_DELAY));
    }
}
