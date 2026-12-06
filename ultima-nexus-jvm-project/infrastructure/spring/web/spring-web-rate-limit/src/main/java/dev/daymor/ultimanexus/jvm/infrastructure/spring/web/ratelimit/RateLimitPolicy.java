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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * An immutable, parsed token-bucket rate-limit policy: how many
 * tokens refill per window, the total bucket capacity (steady count
 * plus burst allowance), and the action on exhaustion.
 *
 * <p>
 * Instances are produced by {@link #parse(String, int, String)} from
 * a {@code "<count>/<window>"} expression. The {@link #capacity()} is
 * the steady {@code count} plus the burst allowance, while
 * {@link #refillTokens()} is the steady {@code count} alone — so a
 * client may spend up to {@code capacity} tokens in an initial burst
 * but is then throttled to {@code refillTokens} per
 * {@link #window()}. This is the greedy-refill token bucket the
 * framework configures in Bucket4j.
 * </p>
 *
 * @param  refillTokens the steady token count refilled each window
 *                      (always {@code >= 1}).
 * @param  capacity     the bucket capacity — steady count plus burst
 *                      allowance (always {@code >= refillTokens}).
 * @param  window       the refill window.
 * @param  onExceed     the action taken when the bucket is empty.
 * @author              Malcolm Rozé
 * @see                 RateLimitWindow
 * @since               0.9.0
 */
public record RateLimitPolicy(long refillTokens, long capacity, RateLimitWindow window, ExceedAction onExceed) {

    /** Separator between the count and the window in a rate expression. */
    private static final char EXPRESSION_SEPARATOR = '/';

    /** Smallest legal refill / steady-rate token count. */
    private static final long MIN_TOKENS = 1L;

    /**
     * Canonical constructor validating the token counts and the
     * non-null components.
     */
    public RateLimitPolicy {

        Objects.requireNonNull(window, "window");
        Objects.requireNonNull(onExceed, "onExceed");

        if (refillTokens < MIN_TOKENS) {

            throw new IllegalArgumentException("refillTokens must be >= 1, got " + refillTokens);
        }

        if (capacity < refillTokens) {

            throw new IllegalArgumentException(
                "capacity (" + capacity + ") must be >= refillTokens (" + refillTokens + ')');
        }
    }

    /**
     * Returns the refill period of this policy's window.
     *
     * @return the window duration.
     */
    public Duration windowDuration() {

        return window.duration();
    }

    /**
     * Parses a {@code "<count>/<window>"} rate expression into a
     * policy, applying the burst allowance and exceed action.
     *
     * <p>
     * Returns {@code null} when the expression is blank or malformed
     * (non-positive count, unknown window, missing separator). A
     * {@code null} return means "no limit applies", which callers
     * treat as pass-through.
     * </p>
     *
     * @param  expression the rate expression (e.g.
     *                    {@code "100/minute"}); may be {@code null}
     *                    or blank.
     * @param  burst      extra tokens above the steady count a client
     *                    may spend in a burst; negative values are
     *                    clamped to {@code 0}.
     * @param  onExceed   the exceed-action token (e.g.
     *                    {@code "REJECT"}); unknown tokens fall back
     *                    to {@link ExceedAction#REJECT}.
     * @return            the parsed policy, or {@code null} when the
     *                    expression yields no limit.
     */
    public static @Nullable
        RateLimitPolicy parse(final @Nullable String expression, final int burst, final @Nullable String onExceed) {

        if (expression == null) {

            return null;
        }
        final int separator = expression.indexOf(EXPRESSION_SEPARATOR);

        if (separator <= 0 || separator == expression.length() - 1) {

            return null;
        }
        return fromParts(expression, separator, burst, onExceed);
    }

    private static @Nullable RateLimitPolicy fromParts(
        final String expression, final int separator, final int burst, final @Nullable String onExceed) {

        final long count = parseCount(expression.substring(0, separator));
        final RateLimitWindow window = RateLimitWindow.fromToken(expression.substring(separator + 1));

        if (count < MIN_TOKENS || window == null) {

            return null;
        }
        return new RateLimitPolicy(count, count + Math.max(0, burst), window, ExceedAction.fromToken(onExceed));
    }

    private static long parseCount(final String raw) {

        try {

            return Long.parseLong(raw.strip());
        } catch (final NumberFormatException ignored) {

            return -1;
        }
    }

    /**
     * The action taken when a client exhausts its bucket.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum ExceedAction {

        /** Reject the request immediately with {@code 429 Too Many Requests}. */
        REJECT,

        /**
         * Hold the request until a token refills, then let it through.
         *
         * <p>
         * The wait is bounded by the configured maximum
         * ({@code ultima-nexus.rate-limit.throttle.max-wait}): a request that would wait longer is refused with
         * {@code 429 Too Many Requests} exactly as {@link #REJECT} refuses it, so waiting callers never pile up
         * without limit. The servlet stack parks the request thread for the wait; the reactive stack delays the
         * exchange without holding any thread.
         * </p>
         *
         * @see RateLimitThrottle
         */
        THROTTLE;

        /**
         * Resolves the exceed-action token, falling back to
         * {@link #REJECT} for blank or unknown input.
         *
         * @param  token the action token; may be {@code null}.
         * @return       the resolved action, never {@code null}.
         */
        public static ExceedAction fromToken(final @Nullable String token) {

            if (token == null || token.isBlank()) {

                return REJECT;
            }

            try {

                return valueOf(token.strip().toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException ignored) {

                return REJECT;
            }
        }
    }
}
