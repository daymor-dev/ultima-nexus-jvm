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
 * An audio file the renderer will never convert, however often it is retried.
 *
 * <p>
 * An {@link IllegalArgumentException}, which is how a background derivation recognises a refused file: the job
 * fails at once with no retry, the stored source stays in place, and the message is what the derivation's
 * {@code lastError} shows, so it names the {@link Reason} and never a path, a command line or a tool's raw
 * output.
 * </p>
 *
 * {@snippet :
 *
 * throw new AudioRefusedException(AudioRefusedException.Reason.TOO_LONG,
 *     "The audio plays for 5 h; at most 3 h are encoded.");
 * }
 *
 * @author Malcolm Rozé
 * @see    AudioRenditionPort
 * @since  0.9.0
 */
public final class AudioRefusedException extends IllegalArgumentException {

    /** Fixed rather than generated: never serialised, but a {@code Throwable} is serializable. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The name of the reason argument, for the null check. */
    private static final String REASON_ARGUMENT = "reason";

    /** Why the file was refused. */
    private final Reason refusal;

    /**
     * Creates the refusal.
     *
     * @param reason  why the file was refused.
     * @param message a sentence for the administrator who reads the derivation's last error.
     */
    public AudioRefusedException(final Reason reason, final String message) {

        super(message);
        this.refusal = Objects.requireNonNull(reason, REASON_ARGUMENT);
    }

    /**
     * Creates the refusal, keeping what caused it for the log.
     *
     * @param reason  why the file was refused.
     * @param message a sentence for the administrator who reads the derivation's last error.
     * @param cause   the underlying failure.
     */
    public AudioRefusedException(final Reason reason, final String message, final Throwable cause) {

        super(message, cause);
        this.refusal = Objects.requireNonNull(reason, REASON_ARGUMENT);
    }

    /**
     * Why the file was refused.
     *
     * @return the reason.
     */
    public Reason reason() {

        return refusal;
    }

    /**
     * The reasons a file is refused.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Reason {

        /** The file plays longer than the renderer is willing to encode. */
        TOO_LONG,

        /** A rendition came out larger than the renderer is willing to store. */
        OUTPUT_TOO_LARGE,

        /** The encoder read the file and rejected it, or produced a rendition that does not play. */
        ENCODING_FAILED
    }
}
