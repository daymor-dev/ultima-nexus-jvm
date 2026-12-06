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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import org.jspecify.annotations.Nullable;

/**
 * The raw bulk-related query-parameter values a controller read
 * from the request URI, before {@link BulkPreferHeaderParser}
 * normalises them.
 *
 * <p>
 * Each component is the verbatim string Spring bound for the
 * corresponding {@code @RequestParam}, or {@code null} when the
 * parameter was absent. {@code dryRun} and {@code confirmEmpty} are
 * treated as boolean flags (the literal {@code "true"},
 * case-insensitive, is the only value that turns them on);
 * {@code limit} must parse to a positive integer; {@code order}
 * names the unique ordering column required whenever {@code limit}
 * is present.
 * </p>
 *
 * {@snippet :
 *
 * BulkQueryParams params = new BulkQueryParams("true", "100", "createdAt", null);
 *
 * BulkPreferences prefs = parser.parse(preferHeaders, params);
 * }
 *
 * @param  dryRun       the {@code ?dryRun} value, or {@code null}.
 * @param  limit        the {@code ?limit} value, or {@code null}.
 * @param  order        the {@code ?order} value, or {@code null}.
 * @param  confirmEmpty the {@code ?confirmEmpty} value, or
 *                      {@code null}.
 * @author              Malcolm Rozé
 * @see                 BulkPreferHeaderParser
 * @since               0.9.0
 */
public record BulkQueryParams(
    @Nullable String dryRun, @Nullable String limit, @Nullable String order, @Nullable String confirmEmpty) {

    /**
     * Returns the "no bulk query parameters present" value — every
     * component {@code null}.
     *
     * @return an empty {@code BulkQueryParams}.
     */
    public static BulkQueryParams none() {

        return new BulkQueryParams(null, null, null, null);
    }
}
