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
 * The bound-related per-request directives a bulk or filtered-write
 * controller parsed: the {@code Prefer: max-affected=N} downward
 * cap and the {@code ?limit=N} + {@code ?order=column} bounded-
 * write pair. Grouped so {@link BulkPreferences} stays a compact
 * record.
 *
 * <p>
 * Each field is {@code null} when the request did not express the
 * corresponding directive. A {@link #limit()} without an
 * {@link #order()} is rejected by {@link BulkSafetyValidator} (a
 * bounded write must name a unique ordering column so the bound is
 * deterministic). A {@link #maxAffectedOverride()} larger than the
 * configured cap is clamped down — the directive can only narrow,
 * never widen.
 * </p>
 *
 * {@snippet :
 *
 * BulkLimitPreferences bounds = new BulkLimitPreferences(250, 100, "createdAt");
 * }
 *
 * @param  maxAffectedOverride a downward-only per-request cap on
 *                             the affected-row count, or
 *                             {@code null}.
 * @param  limit               the {@code ?limit=N} bound, or
 *                             {@code null}.
 * @param  order               the {@code ?order=column} ordering
 *                             column, or {@code null}.
 * @author                     Malcolm Rozé
 * @see                        BulkPreferences
 * @since                      0.9.0
 */
public record BulkLimitPreferences(
    @Nullable Integer maxAffectedOverride, @Nullable Integer limit, @Nullable String order) {

    /**
     * Returns the "no bounds expressed" value — every field
     * {@code null}.
     *
     * @return an empty {@code BulkLimitPreferences}.
     */
    public static BulkLimitPreferences none() {

        return new BulkLimitPreferences(null, null, null);
    }
}
