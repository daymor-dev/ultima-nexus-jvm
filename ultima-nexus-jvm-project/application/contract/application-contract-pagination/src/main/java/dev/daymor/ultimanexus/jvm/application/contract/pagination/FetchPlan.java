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

package dev.daymor.ultimanexus.jvm.application.contract.pagination;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A vendor-neutral plan describing which dotted relationship paths
 * a read request wants eagerly fetched along with the result rows.
 *
 * <p>
 * A {@code FetchPlan} is consumed by persistence adapters to avoid
 * the N+1 query problem when downstream code (serializers, view
 * mappers, business logic) accesses lazily-loaded relationships on
 * the returned entities. Adapters translate the plan into their
 * native fetch-control mechanism (Spring Data
 * {@code EntityGraph}, JOOQ multiset, MongoDB lookup, ...). The
 * plan itself carries no persistence-specific information.
 * </p>
 *
 * <p>
 * Each path is a dotted segment chain into the entity graph:
 * </p>
 * <ul>
 * <li>{@code "company"} — fetch the singular {@code company}
 * relationship.</li>
 * <li>{@code "company.address"} — fetch {@code company} AND its
 * embedded {@code address}; persistence adapters create a
 * subgraph node per intermediate segment.</li>
 * <li>{@code "tags"} — fetch a {@code *ToMany} relationship.
 * Pagination over more than one collection-typed path on the same
 * entity is rejected at the persistence boundary because Hibernate
 * raises {@code MultipleBagFetchException} and forcing an in-memory
 * merge is a hidden performance cliff.</li>
 * </ul>
 *
 * <p>
 * The empty fetch plan ({@link #empty()}) preserves the framework
 * default: every relationship stays {@code LAZY} unless the caller
 * opts in. Composition is additive; merging two plans returns the
 * deduplicated union of their paths in insertion order.
 * </p>
 *
 * {@snippet :
 *
 * FetchPlan plan = FetchPlan.of("company", "tags");
 *
 * FetchPlan nested = FetchPlan.of("company.address");
 *
 * FetchPlan combined = plan.merge(nested);
 *
 * FetchPlan empty = FetchPlan.empty();
 * }
 *
 * @param  paths The dotted relationship paths to eagerly fetch.
 *               The list is defensively copied, deduplicated while
 *               preserving insertion order, and forbidden to
 *               contain {@code null} or blank entries.
 * @author       Malcolm Rozé
 * @see          FindAllQuery
 * @since        0.9.0
 */
public record FetchPlan(List<String> paths) {

    /** Shared singleton for the empty fetch plan. */
    private static final FetchPlan EMPTY = new FetchPlan(List.of());

    /**
     * Canonical constructor performing null and blank validation
     * and deduplicating while preserving insertion order.
     */
    public FetchPlan {

        Objects.requireNonNull(paths, "paths");
        final Set<String> deduped = new LinkedHashSet<>(paths.size());

        for (final String path: paths) {

            if (path == null || path.isBlank()) {

                throw new IllegalArgumentException("fetch plan path must not be null or blank");
            }
            deduped.add(path);
        }
        paths = Collections.unmodifiableList(new ArrayList<>(deduped));
    }

    /**
     * Returns the empty fetch plan: no relationships eagerly
     * fetched, framework default of pure {@code LAZY} loading.
     *
     * @return The empty {@code FetchPlan} singleton.
     */
    public static FetchPlan empty() {

        return EMPTY;
    }

    /**
     * Creates a fetch plan with the given dotted paths.
     *
     * @param  paths The dotted relationship paths to fetch.
     * @return       A new {@code FetchPlan} with the given paths.
     */
    public static FetchPlan of(final String... paths) {

        return new FetchPlan(Arrays.asList(paths));
    }

    /**
     * Creates a fetch plan from the given list of dotted paths.
     *
     * @param  paths The dotted relationship paths to fetch.
     * @return       A new {@code FetchPlan} with the given paths.
     */
    public static FetchPlan of(final List<String> paths) {

        return new FetchPlan(paths);
    }

    /**
     * Returns {@code true} when this plan has no fetch paths.
     *
     * @return {@code true} if {@link #paths()} is empty.
     */
    public boolean isEmpty() {

        return paths.isEmpty();
    }

    /**
     * Returns a new {@code FetchPlan} whose paths are the
     * deduplicated union of this plan's and {@code other}'s, with
     * this plan's insertion order preserved before the new entries
     * from {@code other}.
     *
     * @param  other The other plan to union with this one.
     * @return       A new {@code FetchPlan} with the merged paths.
     */
    public FetchPlan merge(final FetchPlan other) {

        Objects.requireNonNull(other, "other");

        if (other.isEmpty()) {

            return this;
        }

        if (isEmpty()) {

            return other;
        }
        final List<String> merged = new ArrayList<>(paths.size() + other.paths.size());
        merged.addAll(paths);
        merged.addAll(other.paths);
        return new FetchPlan(merged);
    }
}
