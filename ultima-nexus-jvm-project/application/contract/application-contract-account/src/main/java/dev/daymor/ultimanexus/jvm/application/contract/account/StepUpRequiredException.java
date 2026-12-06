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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.io.Serial;
import java.time.Duration;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * The action needs a more recent authentication than the session has.
 *
 * <p>
 * An adapter answers it with {@code 401} and the RFC 9470 challenge
 * {@code WWW-Authenticate: Bearer error="insufficient_user_authentication", max_age=...}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> allowed = stepUp.require(claims); // may fail with StepUpRequiredException
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class StepUpRequiredException extends BaseException {

    /** The code, and the RFC 9470 error, a missing step-up is reported under. */
    public static final String CODE = "insufficient_user_authentication";

    @Serial
    private static final long serialVersionUID = -2716303394218240159L;

    /** How recent the authentication must be, in seconds. */
    private final long maxAgeSeconds;

    /**
     * Creates the exception.
     *
     * @param maxAge how recent the authentication must be.
     */
    public StepUpRequiredException(final Duration maxAge) {

        super(CODE, "A more recent sign-in is required for this action.");
        this.maxAgeSeconds = maxAge.toSeconds();
    }

    /**
     * How recent the authentication must be.
     *
     * @return the {@code max_age} of the challenge.
     */
    public Duration maxAge() {

        return Duration.ofSeconds(maxAgeSeconds);
    }
}
