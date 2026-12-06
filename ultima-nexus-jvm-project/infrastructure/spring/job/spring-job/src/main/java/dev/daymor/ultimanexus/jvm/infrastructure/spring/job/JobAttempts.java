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

import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobClaim;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;

/**
 * Decides and reports how an attempt of a background job ends.
 *
 * <p>
 * Shared by the blocking and the reactive worker, which differ only in how
 * they call the store: the same failure is retried at the same moment or
 * given up with the same reason, and logged the same way, on either stack.
 * </p>
 *
 * {@snippet :
 *
 * JobAttempts.FailurePlan plan = JobAttempts.plan(definition, claim, failure, now);
 *
 * JobOutcome outcome = JobAttempts.recorded(claim, plan.outcome(), failure);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobWorker
 * @since  0.9.0
 */
public final class JobAttempts {

    /** Reports failed attempts and results discarded because the claim was lost. */
    private static final Logger LOGGER = LoggerFactory.getLogger(JobAttempts.class);

    /** How deep the causes are followed to the innermost one. */
    private static final int MAX_CAUSE_DEPTH = 16;

    /** The longest cause text put in the log line. */
    private static final int MAX_CAUSE_TEXT = 200;

    private JobAttempts() {

        // Not instantiable
    }

    /**
     * Decides what a failed attempt leads to.
     *
     * {@snippet :
     *
     * JobAttempts.FailurePlan plan = JobAttempts.plan(definition, claim, failure, Instant.now());
     * }
     *
     * @param  definition how the job's kind is run.
     * @param  claim      the claim whose attempt failed.
     * @param  failure    what the attempt failed with.
     * @param  now        the current instant.
     * @return            when the job runs again, or that it is given up,
     *                    with the reason to record.
     */
    public static FailurePlan plan(
        final JobDefinition definition, final JobClaim claim, final Throwable failure, final Instant now) {

        return new FailurePlan(
            definition.retryPolicy().nextAttemptAt(claim.job().attempts(), failure, now).orElse(null),
            JobFailures.describe(failure));
    }

    /**
     * Reports an attempt whose outcome the store recorded, logging it when it
     * failed.
     *
     * {@snippet :
     *
     * JobOutcome outcome = JobAttempts.recorded(claim, JobOutcome.GAVE_UP, failure);
     * }
     *
     * @param  claim   the claim whose attempt ended.
     * @param  outcome the outcome that was recorded.
     * @param  failure what the attempt failed with, or {@code null}.
     * @return         the outcome.
     */
    public static
        JobOutcome recorded(final JobClaim claim, final JobOutcome outcome, final @Nullable Throwable failure) {

        if (failure != null && LOGGER.isWarnEnabled()) {

            LOGGER.warn("{}", line(claim, outcome, failure));
        }
        return outcome;
    }

    /**
     * Writes the line that reports a failed attempt: the job, the attempt, what became of it, the reason that was
     * recorded and the innermost cause when it says more.
     *
     * <p>
     * A failure that names its reason ({@link dev.daymor.ultimanexus.jvm.application.contract.job.JobFailureReason}) is
     * reported by that reason alone, which already holds the sanitized words of its cause. Any other failure adds its
     * innermost cause, named by its type and its first line, cut short, so an operator reading the log sees what the
     * driver or the library said without a stack trace.
     * </p>
     *
     * {@snippet :
     *
     * String line = JobAttempts.line(claim, JobOutcome.RETRY_SCHEDULED, failure);
     * }
     *
     * @param  claim   the claim whose attempt failed.
     * @param  outcome what was recorded.
     * @param  failure what the attempt failed with.
     * @return         the line.
     */
    public static String line(final JobClaim claim, final JobOutcome outcome, final Throwable failure) {

        final String id = claim.job().id();
        final String kind = claim.job().kind();
        final int attempt = claim.job().attempts();
        final String reason = JobFailures.describe(failure);

        return "Job "
            + id
            + " of kind "
            + kind
            + " failed on attempt "
            + attempt
            + " ("
            + outcome.tagValue()
            + "): "
            + reason
            + causeOf(failure, reason);
    }

    private static String causeOf(final Throwable failure, final String reason) {

        Throwable root = failure;

        for (int depth = 0; depth < MAX_CAUSE_DEPTH && root.getCause() != null; depth++) {

            root = root.getCause();
        }
        final String message = root.getMessage();

        // A failure that named its reason already carries the sanitized words of its cause; the raw ones stay out.
        if (root.equals(failure)
            || message == null
            || message.isBlank()
            || reason.contains(message)
            || JobFailures.reasonKey(failure).isPresent()) {

            return "";
        }
        final String firstLine = message.lines().findFirst().orElse("").strip();

        return " [cause: "
            + root.getClass().getSimpleName()
            + ": "
            + firstLine.substring(0, Math.min(firstLine.length(), MAX_CAUSE_TEXT))
            + "]";
    }

    /**
     * Reports an attempt whose outcome the store refused because the claim
     * was no longer this worker's: its lease had lapsed and another worker
     * took the job.
     *
     * {@snippet :
     *
     * JobOutcome outcome = JobAttempts.lost(claim);
     * }
     *
     * @param  claim the claim whose attempt ended.
     * @return       {@link JobOutcome#CLAIM_LOST}.
     */
    public static JobOutcome lost(final JobClaim claim) {

        if (LOGGER.isWarnEnabled()) {

            final String id = claim.job().id();
            LOGGER.warn("Job {} ended after its lease lapsed and another worker took it; its result was discarded.",
                id);
        }
        return JobOutcome.CLAIM_LOST;
    }

    /**
     * What a failed attempt leads to.
     *
     * {@snippet :
     *
     * JobOutcome outcome = JobAttempts.plan(definition, claim, failure, now).outcome();
     * }
     *
     * @param retryAt when the job runs again, or {@code null} when it is given
     *                up.
     * @param reason  the reason to record.
     */
    public record FailurePlan(@Nullable Instant retryAt, String reason) {

        /**
         * Returns the outcome this plan records.
         *
         * @return {@link JobOutcome#RETRY_SCHEDULED} or
         *         {@link JobOutcome#GAVE_UP}.
         */
        public JobOutcome outcome() {

            if (retryAt == null) {

                return JobOutcome.GAVE_UP;
            }
            return JobOutcome.RETRY_SCHEDULED;
        }
    }
}
