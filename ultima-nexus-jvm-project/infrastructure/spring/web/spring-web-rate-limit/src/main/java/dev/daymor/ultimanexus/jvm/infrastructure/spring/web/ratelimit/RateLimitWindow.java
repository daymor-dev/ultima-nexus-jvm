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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit;

import java.time.Duration;
import java.util.Locale;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The refill window of a token-bucket rate limit — the period over
 * which the steady token count is replenished.
 *
 * <p>
 * Parsed from the textual suffix of a {@code "<count>/<window>"}
 * rate expression (e.g. the {@code minute} in {@code "100/minute"}).
 * Both the singular and plural spellings are accepted so
 * {@code "1/second"} and {@code "60/seconds"} both resolve.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimitPolicy
 * @since  0.9.0
 */
public enum RateLimitWindow {

    /** One-second refill window. */
    SECOND(Duration.ofSeconds(1), Set.of("second", "seconds", "s")),

    /** One-minute refill window. */
    MINUTE(Duration.ofMinutes(1), Set.of("minute", "minutes", "min", "m")),

    /** One-hour refill window. */
    HOUR(Duration.ofHours(1), Set.of("hour", "hours", "h")),

    /** One-day refill window. */
    DAY(Duration.ofDays(1), Set.of("day", "days", "d"));

    /** The refill period this window represents. */
    private final Duration period;

    /** Accepted lower-case textual aliases for this window. */
    private final Set<String> aliases;

    RateLimitWindow(final Duration period, final Set<String> aliases) {

        this.period = period;
        this.aliases = aliases;
    }

    /**
     * Returns the refill period of this window.
     *
     * @return the duration.
     */
    public Duration duration() {

        return period;
    }

    /**
     * Parses the textual window suffix of a rate expression,
     * tolerating the singular and plural spellings and surrounding
     * whitespace and case. Returns {@code null} when the token
     * matches no known window.
     *
     * @param  token the window token (e.g. {@code "minute"} or
     *               {@code "minutes"}); may be {@code null}.
     * @return       the matching window, or {@code null} when
     *               unrecognised.
     */
    public static @Nullable RateLimitWindow fromToken(final @Nullable String token) {

        if (token == null) {

            return null;
        }
        final String normalized = token.strip().toLowerCase(Locale.ROOT);

        for (final RateLimitWindow window: values()) {

            if (window.aliases.contains(normalized)) {

                return window;
            }
        }
        return null;
    }
}
