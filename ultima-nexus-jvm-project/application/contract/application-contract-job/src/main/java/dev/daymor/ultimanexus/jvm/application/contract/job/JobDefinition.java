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
import java.util.Objects;

/**
 * How the jobs of one kind are run.
 *
 * <p>
 * Declared by the kind's handler, because the handler is what knows how long
 * its work may take and how much of it one machine can do at once. Every
 * value has a default, so a handler states only what differs.
 * </p>
 *
 * <p>
 * The {@code deadline} bounds one attempt. The worker stops an attempt that
 * outlives it and records it as a failure; the claim's lease is the deadline
 * plus the worker's grace, so another worker takes a job over only once the
 * worker that claimed it is certainly gone.
 * </p>
 *
 * {@snippet :
 *
 * JobDefinition transcode = JobDefinition.of("track.transcode")
 *     .withDeadline(Duration.ofMinutes(10))
 *     .withConcurrency(1)
 *     .withKeyPolicy(JobKeyPolicy.REPLACE)
 *     .withDedupeScope(JobDedupeScope.WHILE_ACTIVE)
 *     .withRetryPolicy(JobRetryPolicy.defaultPolicy().withMaxAttempts(5));
 * }
 *
 * @param  kind        the stable name jobs of this kind are enqueued under.
 * @param  retryPolicy when a failed attempt runs again, and when the job is
 *                     given up.
 * @param  deadline    how long one attempt may run before it is stopped.
 * @param  concurrency how many jobs of this kind one instance runs at once.
 * @param  keyPolicy   what a newer job for a key does to the older ones still
 *                     waiting.
 * @param  dedupeScope how long a dedupe key keeps a repeated request from
 *                     creating another job.
 * @author             Malcolm Rozé
 * @see                JobHandler#definition()
 * @since              0.9.0
 */
public record JobDefinition(
    String kind, JobRetryPolicy retryPolicy, Duration deadline, int concurrency, JobKeyPolicy keyPolicy,
    JobDedupeScope dedupeScope) {

    /** How long one attempt may run by default. */
    private static final Duration DEFAULT_DEADLINE = Duration.ofMinutes(10);

    /** How many jobs of a kind one instance runs at once by default. */
    private static final int DEFAULT_CONCURRENCY = 1;

    /**
     * Canonical constructor enforcing a runnable definition.
     *
     * @param kind        the job kind.
     * @param retryPolicy the retry schedule.
     * @param deadline    the per-attempt deadline.
     * @param concurrency the per-instance concurrency.
     * @param keyPolicy   the key policy.
     * @param dedupeScope the dedupe scope.
     */
    public JobDefinition {

        JobRequest.requireIdentifier(kind, "kind");
        Objects.requireNonNull(retryPolicy, "retryPolicy");
        Objects.requireNonNull(deadline, "deadline");
        Objects.requireNonNull(keyPolicy, "keyPolicy");
        Objects.requireNonNull(dedupeScope, "dedupeScope");

        if (deadline.isNegative() || deadline.isZero()) {

            throw new IllegalArgumentException("deadline must be positive");
        }

        if (concurrency < DEFAULT_CONCURRENCY) {

            throw new IllegalArgumentException("concurrency must be at least 1");
        }
    }

    /**
     * Returns the definition of a kind with every default: the default retry
     * schedule, a ten-minute deadline, one job at a time, and every job run.
     *
     * {@snippet :
     *
     * JobDefinition report = JobDefinition.of("report.render");
     * }
     *
     * @param  kind the stable name jobs of this kind are enqueued under.
     * @return      the definition.
     */
    public static JobDefinition of(final String kind) {

        return new JobDefinition(kind, JobRetryPolicy.defaultPolicy(), DEFAULT_DEADLINE, DEFAULT_CONCURRENCY,
            JobKeyPolicy.QUEUE, JobDedupeScope.ALWAYS);
    }

    /**
     * Returns a copy with another retry schedule.
     *
     * {@snippet :
     *
     * JobDefinition definition = JobDefinition.of("report.render").withRetryPolicy(policy);
     * }
     *
     * @param  policy when a failed attempt runs again.
     * @return        the adjusted definition.
     */
    public JobDefinition withRetryPolicy(final JobRetryPolicy policy) {

        return new JobDefinition(kind, policy, deadline, concurrency, keyPolicy, dedupeScope);
    }

    /**
     * Returns a copy with another per-attempt deadline.
     *
     * {@snippet :
     *
     * JobDefinition definition = JobDefinition.of("report.render").withDeadline(Duration.ofMinutes(2));
     * }
     *
     * @param  timeout how long one attempt may run.
     * @return         the adjusted definition.
     */
    public JobDefinition withDeadline(final Duration timeout) {

        return new JobDefinition(kind, retryPolicy, timeout, concurrency, keyPolicy, dedupeScope);
    }

    /**
     * Returns a copy with another per-instance concurrency.
     *
     * {@snippet :
     *
     * JobDefinition definition = JobDefinition.of("mail.send").withConcurrency(8);
     * }
     *
     * @param  parallelism how many jobs of this kind one instance runs at once.
     * @return             the adjusted definition.
     */
    public JobDefinition withConcurrency(final int parallelism) {

        return new JobDefinition(kind, retryPolicy, deadline, parallelism, keyPolicy, dedupeScope);
    }

    /**
     * Returns a copy with another key policy.
     *
     * {@snippet :
     *
     * JobDefinition definition = JobDefinition.of("track.transcode").withKeyPolicy(JobKeyPolicy.REPLACE);
     * }
     *
     * @param  policy what a newer job for a key does to older waiting ones.
     * @return        the adjusted definition.
     */
    public JobDefinition withKeyPolicy(final JobKeyPolicy policy) {

        return new JobDefinition(kind, retryPolicy, deadline, concurrency, policy, dedupeScope);
    }

    /**
     * Returns a copy with another dedupe scope.
     *
     * {@snippet :
     *
     * JobDefinition definition = JobDefinition.of("ai.backfill").withDedupeScope(JobDedupeScope.WHILE_ACTIVE);
     * }
     *
     * @param  scope how long a dedupe key keeps a repeated request from creating another job.
     * @return       the adjusted definition.
     */
    public JobDefinition withDedupeScope(final JobDedupeScope scope) {

        return new JobDefinition(kind, retryPolicy, deadline, concurrency, keyPolicy, scope);
    }
}
