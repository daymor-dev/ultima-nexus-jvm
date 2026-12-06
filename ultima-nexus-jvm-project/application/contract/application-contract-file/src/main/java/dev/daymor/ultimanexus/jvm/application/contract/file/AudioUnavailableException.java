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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.io.Serial;
import java.util.Objects;

/**
 * An audio conversion that could not finish, for a reason a later attempt may not meet.
 *
 * <p>
 * An {@link IllegalStateException}: not a verdict on the file, so a background derivation retries it on the
 * queue's schedule and, once the attempts are spent, leaves the job {@code FAILED} for an administrator to
 * retry after the cause is fixed. The message is sanitised like {@link AudioRefusedException}'s.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AudioRenditionPort
 * @since  0.9.0
 */
public final class AudioUnavailableException extends IllegalStateException {

    /** Fixed rather than generated: never serialised, but a {@code Throwable} is serializable. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The name of the reason argument, for the null check. */
    private static final String REASON_ARGUMENT = "reason";

    /** Why the conversion did not finish. */
    private final Reason failure;

    /**
     * Creates the failure.
     *
     * @param reason  why the conversion did not finish.
     * @param message a sentence for the administrator who reads the derivation's last error.
     * @param cause   the underlying failure, kept for the log.
     */
    public AudioUnavailableException(final Reason reason, final String message, final Throwable cause) {

        super(message, cause);
        this.failure = Objects.requireNonNull(reason, REASON_ARGUMENT);
    }

    /**
     * Creates the failure when nothing underlies it.
     *
     * @param reason  why the conversion did not finish.
     * @param message a sentence for the administrator who reads the derivation's last error.
     */
    public AudioUnavailableException(final Reason reason, final String message) {

        super(message);
        this.failure = Objects.requireNonNull(reason, REASON_ARGUMENT);
    }

    /**
     * Why the conversion did not finish.
     *
     * @return the reason.
     */
    public Reason reason() {

        return failure;
    }

    /**
     * The reasons a conversion does not finish.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Reason {

        /** The encoder outlived its timeout and was stopped. */
        TIMED_OUT,

        /** The ffmpeg or ffprobe executable could not be started: the host lacks it. */
        TOOL_UNAVAILABLE,

        /** The worker was interrupted. */
        INTERRUPTED,

        /** The working files could not be written or read. */
        WORKING_FILES
    }
}
