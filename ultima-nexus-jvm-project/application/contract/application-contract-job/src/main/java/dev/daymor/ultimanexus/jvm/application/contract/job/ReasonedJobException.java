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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Thrown by a job handler for a failure whose reason a run can report: an AI provider that is overloaded, a quota that
 * is spent.
 *
 * <p>
 * The job is retried on the kind's backoff schedule like any other failure (use {@link JobRetryAtException} to retry at
 * a stated instant, {@link NonRetryableJobException} to give up). The message is recorded with the reason key and shown
 * to whoever follows the run, so it holds fixed words and what a provider said about itself, never a row or a secret.
 * </p>
 *
 * {@snippet :
 *
 * throw new ReasonedJobException(RunFailure.KEY_PREFIX + "ai-provider-unavailable", "The AI provider is busy.", cause);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobFailureReason
 * @since  0.9.0
 */
public class ReasonedJobException extends RuntimeException implements JobFailureReason {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The key of the reason, or {@code null} for a subclass that names none. */
    private final @Nullable String key;

    /**
     * Creates the failure.
     *
     * @param reasonKey the key of the reason, starting with {@link RunFailure#KEY_PREFIX}.
     * @param message   what happened, recorded as the job's last error.
     * @param cause     the underlying failure, or {@code null}.
     */
    public ReasonedJobException(final String reasonKey, final String message, final @Nullable Throwable cause) {

        this(message, cause, Objects.requireNonNull(reasonKey, "reasonKey"));
    }

    /**
     * Creates the failure for a subclass whose reason is optional, such as {@link JobRetryAtException}.
     *
     * @param message   what happened, recorded as the job's last error.
     * @param cause     the underlying failure, or {@code null}.
     * @param reasonKey the key of the reason, or {@code null} for none.
     */
    protected ReasonedJobException(
        final String message, final @Nullable Throwable cause, final @Nullable String reasonKey) {

        super(message, cause);
        this.key = reasonKey;
    }

    @Override
    public @Nullable String reasonKey() {

        return key;
    }
}
