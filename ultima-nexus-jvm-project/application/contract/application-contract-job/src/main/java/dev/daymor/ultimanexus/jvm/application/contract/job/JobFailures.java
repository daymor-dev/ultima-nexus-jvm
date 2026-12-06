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
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Classifies and describes the failure of one job attempt.
 *
 * <p>
 * Shared by every worker so that the blocking and the reactive stack record
 * the same reason and make the same retry decision for the same failure.
 * </p>
 *
 * {@snippet :
 *
 * String reason = JobFailures.describe(failure);
 *
 * boolean worthRetrying = JobFailures.isRetryable(failure);
 * }
 *
 * @author Malcolm Rozé
 * @see    NonRetryableJobException
 * @since  0.9.0
 */
public final class JobFailures {

    /**
     * How deep a cause chain is searched for a non-retryable failure, so a
     * cyclic chain cannot loop forever.
     */
    private static final int MAX_CAUSE_DEPTH = 16;

    /** The stored form of a failure that named its reason. */
    private static final Pattern STORED
        = Pattern.compile("\\[(" + Pattern.quote(RunFailure.KEY_PREFIX) + "[a-z0-9.-]{1,64})\\] (.*)", Pattern.DOTALL);

    /** The name a missing failure is reported under. */
    private static final String FAILURE = "failure";

    private JobFailures() {

        // Not instantiable
    }

    /**
     * Returns whether another attempt could change the outcome.
     *
     * <p>
     * The whole cause chain is searched: a framework or library commonly wraps
     * what a handler threw, and a wrapped {@link NonRetryableJobException}
     * would otherwise be retried until its attempts were spent.
     * </p>
     *
     * {@snippet :
     *
     * JobFailures.isRetryable(new IllegalStateException("store unavailable")); // true
     * }
     *
     * @param  failure what the attempt ended with.
     * @return         {@code false} when a {@link NonRetryableJobException} is
     *                 anywhere in its cause chain.
     */
    public static boolean isRetryable(final Throwable failure) {

        @Nullable
        Throwable current = Objects.requireNonNull(failure, FAILURE);

        for (int depth = 0; depth < MAX_CAUSE_DEPTH && current != null; depth++) {

            if (current instanceof NonRetryableJobException) {

                return false;
            }
            current = current.getCause();
        }
        return true;
    }

    /**
     * Returns the instant a handler asked the job to be retried at.
     *
     * {@snippet :
     *
     * Optional<Instant> at = JobFailures.retryAt(new JobRetryAtException("quota", resetsAt)); // present
     * }
     *
     * @param  failure what the attempt ended with.
     * @return         the instant of the first {@link JobRetryAtException} in its cause chain, or empty.
     */
    public static Optional<Instant> retryAt(final Throwable failure) {

        @Nullable
        Throwable current = Objects.requireNonNull(failure, FAILURE);

        for (int depth = 0; depth < MAX_CAUSE_DEPTH && current != null; depth++) {

            if (current instanceof JobRetryAtException requested) {

                return Optional.of(requested.retryAt());
            }
            current = current.getCause();
        }
        return Optional.empty();
    }

    /**
     * Returns the reason recorded for a failed attempt, trimmed to what the
     * store keeps.
     *
     * <p>
     * A failure that names its reason ({@link JobFailureReason}) is recorded as {@code [key] message}, so a run that
     * follows the job can report the key and the message; any other failure is recorded as its message alone.
     * </p>
     *
     * {@snippet :
     *
     * String reason = JobFailures.describe(new IllegalStateException("ffmpeg exited with 1"));
     * }
     *
     * @param  failure what the attempt ended with.
     * @return         its message, or its type when it has none, at most
     *                 {@link Job#MAX_ERROR_LENGTH} characters.
     */
    public static String describe(final Throwable failure) {

        final Throwable named = reasoned(Objects.requireNonNull(failure, FAILURE)).orElse(null);

        if (named == null) {

            return fitted(messageOf(failure));
        }
        return fitted("[" + ((JobFailureReason) named).reasonKey() + "] " + messageOf(named));
    }

    /**
     * Returns the key of the reason a failure named, found anywhere in its cause chain.
     *
     * {@snippet :
     *
     * Optional<String> key = JobFailures.reasonKey(failure);
     * }
     *
     * @param  failure what the attempt ended with.
     * @return         the key of the first {@link JobFailureReason} that has one, or empty.
     */
    public static Optional<String> reasonKey(final Throwable failure) {

        return reasoned(Objects.requireNonNull(failure, FAILURE)).map(found -> ((JobFailureReason) found).reasonKey());
    }

    /**
     * Reads the reason out of a job's stored last error: the {@code [key] message} {@link #describe(Throwable)} wrote.
     *
     * {@snippet :
     *
     * Optional<RunFailure> reason = JobFailures.storedReason(job.lastError());
     * }
     *
     * @param  lastError the stored text, or {@code null}.
     * @return           the key and the message, or empty when the text names no reason.
     */
    public static Optional<RunFailure> storedReason(final @Nullable String lastError) {

        if (lastError == null) {

            return Optional.empty();
        }
        final Matcher stored = STORED.matcher(lastError);

        if (!stored.matches()) {

            return Optional.empty();
        }
        return Optional.of(new RunFailure(stored.group(1), stored.group(2).strip()));
    }

    private static Optional<Throwable> reasoned(final Throwable failure) {

        @Nullable
        Throwable current = failure;

        for (int depth = 0; depth < MAX_CAUSE_DEPTH && current != null; depth++) {

            if (current instanceof JobFailureReason named && named.reasonKey() != null) {

                return Optional.of(current);
            }
            current = current.getCause();
        }
        return Optional.empty();
    }

    private static String messageOf(final Throwable failure) {

        final String message = failure.getMessage();

        if (message == null || message.isBlank()) {

            return failure.getClass().getName();
        }
        return message;
    }

    /**
     * Trims a reason to the length the store keeps.
     *
     * {@snippet :
     *
     * String stored = JobFailures.fitted(ffmpegDiagnostic);
     * }
     *
     * @param  reason the reason to record.
     * @return        the reason, at most {@link Job#MAX_ERROR_LENGTH}
     *                characters.
     */
    public static String fitted(final String reason) {

        if (reason.length() <= Job.MAX_ERROR_LENGTH) {

            return reason;
        }
        return reason.substring(0, Job.MAX_ERROR_LENGTH);
    }
}
