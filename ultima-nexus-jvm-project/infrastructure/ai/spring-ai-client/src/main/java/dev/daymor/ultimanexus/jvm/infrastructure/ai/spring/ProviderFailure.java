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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.lang.reflect.InvocationTargetException;
import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;

/**
 * Reads the HTTP status and the retry hint a provider put into a failure and
 * builds the typed neutral {@link AiClientException} from them: an
 * {@code AiRateLimitedException}, an {@code AiProviderUnavailableException} or an {@code AiUpstreamErrorException}.
 *
 * <p>
 * Provider SDKs are optional dependencies, so the failure in the cause chain
 * is inspected by its accessors ({@code code()}, {@code getStatusCode()},
 * {@code statusCode()}) instead of by type; the Google GenAI and the Spring
 * REST client exceptions are both read this way. When no accessor yields a
 * status, a quota refusal is recognised from the provider's message
 * ({@code 429}, {@code RESOURCE_EXHAUSTED}, {@code Too Many Requests}) and an outage from
 * {@code 503}, {@code UNAVAILABLE}, {@code overloaded} or {@code high demand}. The
 * retry hint comes from the message's {@code retryDelay}, {@code Retry-After}
 * or "retry in Ns" text.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ProviderFailure {

    /** The accessor names a provider exception exposes its HTTP status through. */
    private static final String[] STATUS_ACCESSORS = {
        "code", "getStatusCode", "statusCode", "getRawStatusCode"
    };

    /** The pattern of a retry hint in a provider's error text. */
    private static final Pattern RETRY_HINT
        = Pattern.compile("(?:retryDelay\\W+|retry-after\\W+|retry in\\s+)(\\d+(?:\\.\\d+)?)\\s*(?:s|sec|seconds)?\\b",
            Pattern.CASE_INSENSITIVE);

    /** The pattern of a quota refusal in a provider's error text. */
    private static final Pattern QUOTA_REFUSAL
        = Pattern.compile("\\b429\\b|resource_exhausted|too many requests", Pattern.CASE_INSENSITIVE);

    /** The pattern of an outage in a provider's error text. */
    private static final Pattern OUTAGE
        = Pattern.compile("\\b503\\b|\\bunavailable\\b|\\boverloaded\\b|high demand", Pattern.CASE_INSENSITIVE);

    /** The status of an outage the provider's text names. */
    private static final int SERVICE_UNAVAILABLE = 503;

    /** Milliseconds in a second. */
    private static final int MILLIS_PER_SECOND = 1000;

    /** The lowest HTTP status an accessor value is accepted as. */
    private static final int MIN_STATUS = 100;

    /** The highest HTTP status an accessor value is accepted as. */
    private static final int MAX_STATUS = 599;

    private ProviderFailure() {

    }

    /**
     * Wraps a failure into the neutral exception, carrying status and retry hint.
     *
     * @param  message the neutral message.
     * @param  cause   the failure the client threw.
     * @return         the exception to throw.
     */
    static AiClientException translate(final String message, final RuntimeException cause) {

        int status = AiClientException.UNKNOWN_STATUS;
        Duration retryAfter = null;

        for (Throwable link = cause; link != null; link = link.getCause()) {

            if (status == AiClientException.UNKNOWN_STATUS) {

                status = statusOf(link);
            }

            if (retryAfter == null) {

                retryAfter = retryHintOf(link.getMessage());
            }
        }

        return AiClientException.of(message, status, retryAfter, cause);
    }

    private static int statusOf(final Throwable link) {

        int found = AiClientException.UNKNOWN_STATUS;

        for (final String accessor: STATUS_ACCESSORS) {

            final int status = readStatus(link, accessor);

            if (found == AiClientException.UNKNOWN_STATUS && status >= MIN_STATUS && status <= MAX_STATUS) {

                found = status;
            }
        }

        if (found == AiClientException.UNKNOWN_STATUS) {

            found = statusOfText(link.getMessage());
        }

        return found;
    }

    private static int statusOfText(final @Nullable String text) {

        int status = AiClientException.UNKNOWN_STATUS;

        if (text != null && QUOTA_REFUSAL.matcher(text).find()) {

            status = AiClientException.TOO_MANY_REQUESTS;
        } else if (text != null && OUTAGE.matcher(text).find()) {

            status = SERVICE_UNAVAILABLE;
        }
        return status;
    }

    private static int readStatus(final Throwable link, final String accessor) {

        int status = AiClientException.UNKNOWN_STATUS;

        try {

            Object value = link.getClass().getMethod(accessor).invoke(link);

            if (value != null && !(value instanceof Number)) {

                value = value.getClass().getMethod("value").invoke(value);
            }

            if (value instanceof Number number) {

                status = number.intValue();
            }
        } catch (final NoSuchMethodException | IllegalAccessException | InvocationTargetException
            | SecurityException exception) {

            status = AiClientException.UNKNOWN_STATUS;
        }

        return status;
    }

    private static @Nullable Duration retryHintOf(final @Nullable String text) {

        if (text == null) {

            return null;
        }

        final Matcher matcher = RETRY_HINT.matcher(text.toLowerCase(Locale.ROOT));

        if (!matcher.find()) {

            return null;
        }

        return Duration.ofMillis(Math.round(Double.parseDouble(matcher.group(1)) * MILLIS_PER_SECOND));
    }
}
