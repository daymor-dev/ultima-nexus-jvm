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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import org.jspecify.annotations.Nullable;

/**
 * Reads the value of a {@code Retry-After} response header into a delay.
 *
 * <p>
 * Both forms RFC 9110 allows are understood: a number of delay-seconds and an
 * HTTP date, the latter measured from the instant of the call. A missing
 * or malformed value yields {@code null}, an already-elapsed one a zero delay, because the caller is already handling a
 * failure.
 * </p>
 *
 * {@snippet :
 *
 * Duration delay = ClientRetryAfter.parse("120");
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientException#retryAfter()
 * @since  0.9.0
 */
public final class ClientRetryAfter {

    private ClientRetryAfter() {}

    /**
     * Parses a {@code Retry-After} header value.
     *
     * @param  header the raw header value, or {@code null}.
     * @return        the delay, or {@code null} when the header is absent or
     *                unreadable.
     */
    public static @Nullable Duration parse(final @Nullable String header) {

        if (header == null || header.isBlank()) {

            return null;
        }
        final String value = header.strip();

        try {

            final long seconds = Long.parseLong(value);
            return Duration.ofSeconds(Math.max(seconds, 0L));
        } catch (final NumberFormatException notSeconds) {

            return untilDate(value);
        }
    }

    private static @Nullable Duration untilDate(final String value) {

        try {

            final Duration until = Duration.between(ZonedDateTime.now(),
                ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME));

            if (until.isNegative()) {

                return Duration.ZERO;
            }
            return until;
        } catch (final DateTimeException unreadable) {

            return null;
        }
    }
}
