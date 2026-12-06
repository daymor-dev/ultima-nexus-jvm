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
 * The AI provider cannot serve the call right now: it is overloaded or temporarily down (HTTP 503, 504, 502 or the
 * overload status 529).
 *
 * <p>
 * The failure passes with time, so a caller may retry later; a governed port first tries the next model of its chain.
 * A web stack answers it {@code 503} with {@code Retry-After} and the code {@code ai_provider_unavailable}, never
 * {@code 500}.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     return structuredPort.complete(prompt, Verdict.class);
 * } catch (AiProviderUnavailableException outage) {
 *
 *     return Verdict.UNKNOWN;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AiClientException#of(String, int, Duration, Throwable)
 * @since  0.9.0
 */
public final class AiProviderUnavailableException extends AiClientException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the failure.
     *
     * @param message    the detail message.
     * @param status     the provider's HTTP status.
     * @param retryAfter how long the provider asked callers to wait, or {@code null}.
     * @param cause      the vendor failure, or {@code null}.
     */
    public AiProviderUnavailableException(
        final String message, final int status, final @Nullable Duration retryAfter, final @Nullable Throwable cause) {

        super(message, status, retryAfter, cause);
    }

    @Override
    public String failureCode() {

        return PROVIDER_UNAVAILABLE_CODE;
    }
}
