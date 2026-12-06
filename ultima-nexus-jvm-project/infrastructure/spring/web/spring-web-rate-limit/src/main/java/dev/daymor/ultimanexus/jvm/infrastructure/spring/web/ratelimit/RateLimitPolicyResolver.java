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

import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Resolves the effective {@link RateLimitPolicy} for a request from
 * the {@link RateLimited} marker and the request's tier.
 *
 * <p>
 * When the request's tier (from the {@code X-RateLimit-Tier} header,
 * passed in by the interceptor) matches one of the marker's
 * {@link RateLimited#tier() tier} entries, that tier's expression is
 * used; otherwise the base {@link RateLimited#value()} applies. A
 * blank or absent tier always uses the base limit. The burst
 * allowance and exceed action from the marker apply to whichever
 * expression wins.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    RateLimited
 * @see    RateLimitPolicy
 * @since  0.9.0
 */
public final class RateLimitPolicyResolver {

    /** Separator between the tier name and its expression in a {@code tier} entry. */
    private static final char TIER_SEPARATOR = '=';

    private RateLimitPolicyResolver() {

        // Not instantiable
    }

    /**
     * Resolves the effective policy for the given marker and request
     * tier. Returns {@code null} when neither the matched tier nor
     * the base expression yields a valid limit (the request then
     * passes through unlimited).
     *
     * @param  marker      the resolved {@link RateLimited} marker;
     *                     never {@code null}.
     * @param  requestTier the client's tier from the tier header;
     *                     may be {@code null} or blank.
     * @return             the effective policy, or {@code null} when
     *                     no limit applies.
     */
    public static @Nullable RateLimitPolicy resolve(final RateLimited marker, final @Nullable String requestTier) {

        final String expression = effectiveExpression(marker, requestTier);
        return RateLimitPolicy.parse(expression, marker.burst(), marker.onExceed());
    }

    private static String effectiveExpression(final RateLimited marker, final @Nullable String requestTier) {

        if (requestTier == null || requestTier.isBlank()) {

            return marker.value();
        }
        final String normalizedTier = requestTier.strip().toLowerCase(Locale.ROOT);

        for (final String entry: marker.tier()) {

            final String tierExpression = matchTier(entry, normalizedTier);

            if (tierExpression != null) {

                return tierExpression;
            }
        }
        return marker.value();
    }

    private static @Nullable String matchTier(final String entry, final String normalizedTier) {

        final int separator = entry.indexOf(TIER_SEPARATOR);

        if (separator <= 0 || separator == entry.length() - 1) {

            return null;
        }
        final String name = entry.substring(0, separator).strip().toLowerCase(Locale.ROOT);

        if (name.equals(normalizedTier)) {

            return entry.substring(separator + 1).strip();
        }
        return null;
    }
}
