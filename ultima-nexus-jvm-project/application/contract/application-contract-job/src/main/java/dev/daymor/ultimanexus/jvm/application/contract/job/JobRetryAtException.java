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

import java.io.Serial;
import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Thrown by a job handler whose work can only succeed from a known instant.
 *
 * <p>
 * The job is retried at {@link #retryAt()} instead of on the kind's backoff
 * schedule — for a rate limit or quota that lifts at a stated moment. The
 * attempt still counts against the kind's attempt budget, so a handler that
 * keeps asking is eventually given up. It is recognised anywhere in the cause
 * chain.
 * </p>
 *
 * {@snippet :
 *
 * if (quota.exhausted()) {
 *
 *     throw new JobRetryAtException("Daily quota spent.", quota.resetsAt());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JobFailures#retryAt(Throwable)
 * @since  0.9.0
 */
public class JobRetryAtException extends ReasonedJobException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The earliest instant the job may run again. */
    private final Instant instant;

    /**
     * Creates the failure with its reason and the instant to retry at.
     *
     * @param message why the attempt could not succeed, recorded as the job's last error.
     * @param retryAt the earliest instant the job may run again.
     */
    public JobRetryAtException(final String message, final Instant retryAt) {

        this(message, retryAt, null, null);
    }

    /**
     * Creates the failure with a reason a run can report.
     *
     * {@snippet :
     *
     * throw new JobRetryAtException("The AI quota is spent.", resumeAt, RunFailure.KEY_PREFIX + "ai-quota-exhausted",
     *     refused);
     * }
     *
     * @param message   why the attempt could not succeed, recorded as the job's last error.
     * @param retryAt   the earliest instant the job may run again.
     * @param reasonKey the key of the reason (see {@link JobFailureReason}), or {@code null} for none.
     * @param cause     the underlying failure, or {@code null}.
     */
    public JobRetryAtException(
        final String message, final Instant retryAt, final @Nullable String reasonKey,
        final @Nullable Throwable cause) {

        super(message, cause, reasonKey);
        this.instant = Objects.requireNonNull(retryAt, "retryAt");
    }

    /**
     * Returns the earliest instant the job may run again.
     *
     * {@snippet :
     *
     * Instant at = failure.retryAt();
     * }
     *
     * @return the instant.
     */
    public Instant retryAt() {

        return instant;
    }
}
