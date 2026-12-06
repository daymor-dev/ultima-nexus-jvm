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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.io.Serial;
import java.time.Duration;

import org.jspecify.annotations.Nullable;

/**
 * The AI provider refused the call because a rate or quota limit is used up (HTTP 429).
 *
 * <p>
 * It carries the provider's {@link #retryAfter()} hint when there was one. A web stack answers it {@code 429} with
 * {@code Retry-After} and the code {@code ai_rate_limited}.
 * </p>
 *
 * {@snippet :
 *
 * Duration wait = failure.retryAfter().orElse(Duration.ofMinutes(1));
 * }
 *
 * @author Malcolm Rozé
 * @see    AiClientException#of(String, int, Duration, Throwable)
 * @since  0.9.0
 */
public final class AiRateLimitedException extends AiClientException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the failure.
     *
     * @param message    the detail message.
     * @param retryAfter how long the provider asked callers to wait, or {@code null}.
     * @param cause      the vendor failure, or {@code null}.
     */
    public AiRateLimitedException(
        final String message, final @Nullable Duration retryAfter, final @Nullable Throwable cause) {

        super(message, TOO_MANY_REQUESTS, retryAfter, cause);
    }

    @Override
    public String failureCode() {

        return RATE_LIMITED_CODE;
    }
}
