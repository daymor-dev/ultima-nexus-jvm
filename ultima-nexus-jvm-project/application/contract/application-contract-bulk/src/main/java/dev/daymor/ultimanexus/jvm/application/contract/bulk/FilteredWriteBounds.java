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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import org.jspecify.annotations.Nullable;

/**
 * The per-request execution bounds that apply only to
 * predicate-driven filtered writes ({@code UPDATE_FILTERED} /
 * {@code PATCH_FILTERED} / {@code DELETE_FILTERED}).
 *
 * <p>
 * These flags travel with a {@link BulkLimits} but are inert for
 * body-driven ({@code /bulk}) operations:
 * </p>
 * <ul>
 * <li>{@link #dryRun()} — {@code true} when the caller asked for a
 * preview ({@code ?dryRun=true} / {@code Prefer: tx=rollback}): the
 * write is performed inside a transaction the service rolls back, so
 * the caller gets the would-affect count without any row actually
 * changing.</li>
 * <li>{@link #limit()} — when non-{@code null}, the write affects at
 * most this many rows; the data layer must load the rows ordered by
 * {@link #orderBy()}, take the first {@code limit}, and modify only
 * those (a single-statement {@code UPDATE}/{@code DELETE} cannot
 * carry a {@code LIMIT}, so a bounded write always uses the
 * load-then-modify path). A non-{@code null} {@code limit} is always
 * paired with a non-{@code null} {@code orderBy} — the web layer
 * rejects {@code ?limit} without {@code ?order} before a
 * {@code BulkLimits} is built.</li>
 * <li>{@link #orderBy()} — the entity attribute name the bounded
 * write orders by (ascending). {@code null} when {@link #limit()}
 * is {@code null}.</li>
 * <li>{@link #missingAsDefault()} — {@code true} for
 * {@code Prefer: missing=default} on a filtered {@code PUT}:
 * attributes that are {@code null} in the replacement template keep
 * the target row's current value instead of being overwritten with
 * {@code NULL}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * FilteredWriteBounds bounds = FilteredWriteBounds.bounded(100, "createdAt");
 *
 * if (bounds.limit() != null) {
 *
 *     // load rows ORDER BY bounds.orderBy() ASC, take first bounds.limit(), modify those
 * }
 * }
 *
 * @param  dryRun           {@code true} to execute then roll back,
 *                          returning the would-affect count.
 * @param  limit            the maximum number of rows the filtered
 *                          write may affect, or {@code null} for no
 *                          per-request bound.
 * @param  orderBy          the entity attribute the bounded write
 *                          orders by; {@code null} iff {@code limit}
 *                          is {@code null}.
 * @param  missingAsDefault {@code true} when {@code null} attributes
 *                          in a filtered-{@code PUT} template keep
 *                          the row's current value.
 * @author                  Malcolm Rozé
 * @see                     BulkLimits
 * @since                   0.9.0
 */
public record FilteredWriteBounds(
    boolean dryRun, @Nullable Integer limit, @Nullable String orderBy, boolean missingAsDefault) {

    /** The "no bounds expressed" singleton — no dry-run, no row bound, full-replacement PUT. */
    private static final FilteredWriteBounds NONE = new FilteredWriteBounds(false, null, null, false);

    /**
     * Canonical constructor validating that {@code limit} is
     * positive when present and that {@code orderBy} is supplied
     * iff {@code limit} is.
     *
     * @throws IllegalArgumentException when {@code limit} is
     *                                  non-positive, or when exactly
     *                                  one of {@code limit} /
     *                                  {@code orderBy} is
     *                                  {@code null}.
     */
    public FilteredWriteBounds {

        if (limit != null && limit <= 0) {

            throw new IllegalArgumentException("limit must be positive, but was " + limit);
        }

        if ((limit == null) != (orderBy == null)) {

            throw new IllegalArgumentException("limit and orderBy must both be present or both absent");
        }
    }

    /**
     * Returns the "no bounds expressed" value — no dry-run, no row
     * bound, full-replacement {@code PUT}.
     *
     * @return the empty bounds.
     */
    public static FilteredWriteBounds none() {

        return NONE;
    }

    /**
     * Returns bounds expressing only a dry-run preview.
     *
     * @return bounds with {@code dryRun = true} and no row bound.
     */
    public static FilteredWriteBounds dryRunOnly() {

        return new FilteredWriteBounds(true, null, null, false);
    }

    /**
     * Returns bounds expressing a bounded write of at most
     * {@code limit} rows ordered by {@code orderBy}.
     *
     * @param  limit   the row bound; must be positive.
     * @param  orderBy the ordering attribute; must not be
     *                 {@code null}.
     * @return         bounds carrying the {@code limit} /
     *                 {@code orderBy} pair.
     */
    public static FilteredWriteBounds bounded(final int limit, final String orderBy) {

        return new FilteredWriteBounds(false, limit, orderBy, false);
    }

    /**
     * Returns whether this carries a per-request row bound.
     *
     * @return {@code true} when {@link #limit()} is non-{@code null}.
     */
    public boolean isBounded() {

        return limit != null;
    }
}
