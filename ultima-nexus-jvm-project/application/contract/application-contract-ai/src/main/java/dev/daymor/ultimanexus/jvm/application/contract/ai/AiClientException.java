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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.io.Serial;
import java.time.Duration;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral AI call failure.
 *
 * <p>
 * Thrown by an AI port when a call fails — a transport error reaching the
 * model, a model-side error, or a structured-output parse failure. The active
 * backend translates its own library exception into this neutral type so the
 * generated adapter and the application never depend on a concrete AI
 * library's exception hierarchy.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     return aiCompletionPort.complete(prompt);
 * } catch (AiClientException ex) {
 *
 *     throw new IllegalStateException("enrichment failed", ex);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    AiCompletionPort
 * @since  0.9.0
 */
public class AiClientException extends RuntimeException {

    /** The status of a failure the provider gave none for. */
    public static final int UNKNOWN_STATUS = 0;

    /** The status a provider answers when a quota is exhausted. */
    public static final int TOO_MANY_REQUESTS = 429;

    /** The code of a provider that is overloaded or down. */
    public static final String PROVIDER_UNAVAILABLE_CODE = "ai_provider_unavailable";

    /** The code of a provider that refused the call because a limit is used up. */
    public static final String RATE_LIMITED_CODE = "ai_rate_limited";

    /** The code of any other failure on the provider's side. */
    public static final String UPSTREAM_ERROR_CODE = "ai_upstream_error";

    /** The status a provider answers when it is temporarily unavailable. */
    private static final int SERVICE_UNAVAILABLE = 503;

    /** The status a provider answers when a gateway in front of it failed. */
    private static final int BAD_GATEWAY = 502;

    /** The status a provider answers when a gateway in front of it timed out. */
    private static final int GATEWAY_TIMEOUT = 504;

    /** The status some providers answer when they are overloaded. */
    private static final int OVERLOADED = 529;

    /** How deep into the causes the detail looks. */
    private static final int MAX_CAUSE_DEPTH = 16;

    @Serial
    private static final long serialVersionUID = 1L;

    /** The provider's HTTP status, or {@link #UNKNOWN_STATUS}. */
    private final int httpStatus;

    /** How long the provider asked callers to wait, or {@code null}. */
    private final @Nullable Duration retryHint;

    /**
     * Creates an exception with a message.
     *
     * @param message the detail message.
     */
    public AiClientException(final String message) {

        this(message, UNKNOWN_STATUS, null, null);
    }

    /**
     * Creates an exception with a message and a cause.
     *
     * @param message the detail message.
     * @param cause   the underlying cause.
     */
    public AiClientException(final String message, final Throwable cause) {

        this(message, UNKNOWN_STATUS, null, cause);
    }

    /**
     * Creates an exception carrying what the provider said about the failure.
     *
     * @param message    the detail message.
     * @param status     the provider's HTTP status, {@link #UNKNOWN_STATUS} when
     *                   it gave none.
     * @param retryAfter how long the provider asked callers to wait, or
     *                   {@code null}.
     * @param cause      the underlying cause, or {@code null}.
     */
    public AiClientException(
        final String message, final int status, final @Nullable Duration retryAfter, final @Nullable Throwable cause) {

        super(message, cause);
        this.httpStatus = status;
        this.retryHint = retryAfter;
    }

    /**
     * Returns the provider's HTTP status.
     *
     * @return the status, {@link #UNKNOWN_STATUS} when the provider gave none
     *         (a transport failure, or a parse failure of a structured answer).
     */
    public int status() {

        return httpStatus;
    }

    /**
     * Returns how long the provider asked callers to wait before retrying.
     *
     * @return the wait from {@code Retry-After} or the provider's retry hint,
     *         empty when it gave none.
     */
    public Optional<Duration> retryAfter() {

        return Optional.ofNullable(retryHint);
    }

    /**
     * Tells whether the provider refused the call because a quota is used up.
     *
     * @return {@code true} for HTTP 429.
     */
    public boolean isRateLimited() {

        return httpStatus == TOO_MANY_REQUESTS;
    }

    /**
     * Tells whether the provider is overloaded or temporarily down, so the same call may work a moment later or on
     * another model.
     *
     * @return {@code true} for HTTP 502, 503, 504 and 529.
     */
    public boolean isUnavailable() {

        return httpStatus == SERVICE_UNAVAILABLE
            || httpStatus == BAD_GATEWAY
            || httpStatus == GATEWAY_TIMEOUT
            || httpStatus == OVERLOADED;
    }

    /**
     * Returns the stable, machine-readable code of this failure, which a web stack puts in its problem body and a
     * background run reports as its reason.
     *
     * @return {@link #PROVIDER_UNAVAILABLE_CODE}, {@link #RATE_LIMITED_CODE} or {@link #UPSTREAM_ERROR_CODE}.
     */
    public String failureCode() {

        return UPSTREAM_ERROR_CODE;
    }

    /**
     * Returns what the provider said, with the secrets removed and cut short, for a log line or an operator's screen.
     *
     * @return the sanitized text of the innermost failure of the cause chain that has one (the vendor's), else of this
     *         one; empty when none.
     */
    public String detail() {

        String text = getMessage();

        Throwable link = getCause();

        for (int depth = 0; depth < MAX_CAUSE_DEPTH && link != null; depth++) {

            if (link.getMessage() != null && !link.getMessage().isBlank()) {

                text = link.getMessage();
            }
            link = link.getCause();
        }
        return AiFailureText.sanitize(text);
    }

    /**
     * Creates the failure the provider's status asks for: an {@link AiRateLimitedException} for 429, an
     * {@link AiProviderUnavailableException} for an outage, an {@link AiUpstreamErrorException} for any other status,
     * and a plain {@link AiClientException} when the provider gave none (a transport failure).
     *
     * {@snippet :
     *
     * AiClientException failure = AiClientException.of("completion failed", 503, null, cause);
     * }
     *
     * @param  message    the detail message.
     * @param  status     the provider's HTTP status, {@link #UNKNOWN_STATUS} when it gave none.
     * @param  retryAfter how long the provider asked callers to wait, or {@code null}.
     * @param  cause      the vendor failure, or {@code null}.
     * @return            the typed failure.
     */
    public static AiClientException of(
        final String message, final int status, final @Nullable Duration retryAfter, final @Nullable Throwable cause) {

        final AiClientException plain = new AiClientException(message, status, retryAfter, cause);
        final AiClientException typed;

        if (plain.isRateLimited()) {

            typed = new AiRateLimitedException(message, retryAfter, cause);
        } else if (plain.isUnavailable()) {

            typed = new AiProviderUnavailableException(message, status, retryAfter, cause);
        } else if (status == UNKNOWN_STATUS) {

            typed = plain;
        } else {

            typed = new AiUpstreamErrorException(message, status, retryAfter, cause);
        }
        return typed;
    }
}
