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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;

/**
 * The resolved per-request execution context a bulk service applies
 * before executing an operation.
 *
 * <p>
 * A {@code BulkLimits} is the effective context the data layer
 * receives, after merging the three configuration layers —
 * per-entity {@code @Bulk(...)}, application-wide
 * {@code ultima-nexus.bulk.*}, and any per-request {@code Prefer:}
 * override — plus the per-request {@link FilteredWriteBounds}, into a
 * single immutable value. The service uses {@link #maxItems()} to
 * reject oversized body-driven requests, {@link #maxAffectedRows()}
 * to short-circuit a filtered write whose pre-flight count exceeds
 * the cap, {@link #filterRequiredPolicyFor(BulkOperation)} to decide
 * whether an unfiltered write is allowed,
 * {@link #idempotencyRequiredPolicy()} to decide whether an
 * {@code Idempotency-Key} header is mandatory, and the
 * {@link #filteredWriteBounds()} group (also reachable via the
 * {@link #dryRun()} / {@link #limit()} / {@link #orderBy()} /
 * {@link #missingAsDefault()} shortcuts) to bound a predicate-driven
 * write — execute-then-roll-back for a preview, affect-at-most-N-rows
 * for a bounded write, keep-current-value-for-{@code null} on a
 * filtered {@code PUT}.
 * </p>
 *
 * <p>
 * {@link #filterRequiredPolicyByOp()} maps each
 * {@link BulkOperation} to its filter-required policy because the
 * sensible default differs per verb — {@code ENFORCE} for
 * {@code DELETE_ALL}, {@code WARN} for {@code UPDATE_ALL} /
 * {@code PATCH_ALL}, {@code OFF} for {@code SAVE_ALL} (a create
 * can never accidentally affect the wrong rows). Operations not
 * present in the map fall back to {@code OFF}. The map preserves
 * insertion order and is defensively copied; it never contains
 * {@code null} keys or values.
 * </p>
 *
 * {@snippet :
 *
 * BulkLimits limits = new BulkLimits(100, 10_000,
 *     Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE, BulkOperation.UPDATE_FILTERED, BulkSafety.WARN),
 *     BulkSafety.OFF, FilteredWriteBounds.none());
 *
 * BulkSafety deletePolicy = limits.filterRequiredPolicyFor(BulkOperation.DELETE_ALL); // ENFORCE
 *
 * BulkSafety patchPolicy = limits.filterRequiredPolicyFor(BulkOperation.PATCH_FILTERED); // OFF (absent → default)
 * }
 *
 * @param  maxItems                  the maximum number of items
 *                                   accepted in a body-driven
 *                                   request; must be positive.
 * @param  maxAffectedRows           the maximum number of rows a
 *                                   filtered write may affect;
 *                                   must be positive.
 * @param  filterRequiredPolicyByOp  the per-operation
 *                                   filter-required policy;
 *                                   defensively copied; never
 *                                   {@code null}, may be empty
 *                                   (every operation then
 *                                   defaults to {@link BulkSafety#OFF}).
 * @param  idempotencyRequiredPolicy whether an
 *                                   {@code Idempotency-Key} header
 *                                   is required; never
 *                                   {@code null} (use
 *                                   {@link BulkSafety#OFF} to not
 *                                   require one).
 * @param  filteredWriteBounds       the per-request filtered-write
 *                                   bounds (dry-run, row bound,
 *                                   missing-as-default); never
 *                                   {@code null} (use
 *                                   {@link FilteredWriteBounds#none()}).
 * @author                           Malcolm Rozé
 * @see                              BulkOperation
 * @see                              BulkSafety
 * @see                              FilteredWriteBounds
 * @since                            0.9.0
 */
public record BulkLimits(
    int maxItems, int maxAffectedRows, Map<BulkOperation, BulkSafety> filterRequiredPolicyByOp,
    BulkSafety idempotencyRequiredPolicy, FilteredWriteBounds filteredWriteBounds) {

    /**
     * Canonical constructor defensively copying the policy map
     * (order-preserving, null-rejecting) and validating the caps.
     *
     * @throws NullPointerException     when
     *                                  {@code filterRequiredPolicyByOp},
     *                                  {@code idempotencyRequiredPolicy},
     *                                  or {@code filteredWriteBounds}
     *                                  is {@code null}, or when the
     *                                  map contains a {@code null}
     *                                  key or value.
     * @throws IllegalArgumentException when {@code maxItems} or
     *                                  {@code maxAffectedRows} is
     *                                  not positive.
     */
    public BulkLimits {

        Objects.requireNonNull(filterRequiredPolicyByOp, "filterRequiredPolicyByOp");
        Objects.requireNonNull(idempotencyRequiredPolicy, "idempotencyRequiredPolicy");
        Objects.requireNonNull(filteredWriteBounds, "filteredWriteBounds");

        if (maxItems <= 0) {

            throw new IllegalArgumentException("maxItems must be positive, but was " + maxItems);
        }

        if (maxAffectedRows <= 0) {

            throw new IllegalArgumentException("maxAffectedRows must be positive, but was " + maxAffectedRows);
        }
        final Map<BulkOperation, BulkSafety> copy = new LinkedHashMap<>(filterRequiredPolicyByOp.size());

        for (final Map.Entry<BulkOperation, BulkSafety> entry: filterRequiredPolicyByOp.entrySet()) {

            copy.put(Objects.requireNonNull(entry.getKey(), "filterRequiredPolicyByOp key"),
                Objects.requireNonNull(entry.getValue(), "filterRequiredPolicyByOp value"));
        }
        filterRequiredPolicyByOp = Collections.unmodifiableMap(copy);
    }

    /**
     * Builds limits with {@link FilteredWriteBounds#none()} — the
     * common case for body-driven operations and for any test or
     * caller that does not exercise a filtered-write bound.
     *
     * @param  maxItems                  the body-driven item cap;
     *                                   must be positive.
     * @param  maxAffectedRows           the filtered-write row cap;
     *                                   must be positive.
     * @param  filterRequiredPolicyByOp  the per-operation policy
     *                                   map; never {@code null}.
     * @param  idempotencyRequiredPolicy the idempotency-key policy;
     *                                   never {@code null}.
     * @return                           limits with empty
     *                                   {@link FilteredWriteBounds}.
     */
    public static BulkLimits of(
        final int maxItems, final int maxAffectedRows, final Map<BulkOperation, BulkSafety> filterRequiredPolicyByOp,
        final BulkSafety idempotencyRequiredPolicy) {

        return new BulkLimits(maxItems, maxAffectedRows, filterRequiredPolicyByOp, idempotencyRequiredPolicy,
            FilteredWriteBounds.none());
    }

    /**
     * Returns the filter-required policy for the given operation,
     * defaulting to {@link BulkSafety#OFF} when the operation is
     * not present in the map.
     *
     * @param  operation the bulk operation to look up; never
     *                   {@code null}.
     * @return           the resolved policy; never {@code null}.
     */
    public BulkSafety filterRequiredPolicyFor(final BulkOperation operation) {

        Objects.requireNonNull(operation, "operation");
        return filterRequiredPolicyByOp.getOrDefault(operation, BulkSafety.OFF);
    }

    /**
     * Shortcut for {@code filteredWriteBounds().dryRun()} — whether
     * the caller asked for a preview (execute then roll back).
     *
     * @return {@code true} for a dry-run.
     */
    public boolean dryRun() {

        return filteredWriteBounds.dryRun();
    }

    /**
     * Shortcut for {@code filteredWriteBounds().limit()} — the
     * per-request row bound on a filtered write, or {@code null}.
     *
     * @return the row bound, or {@code null}.
     */
    @Nullable
    public Integer limit() {

        return filteredWriteBounds.limit();
    }

    /**
     * Shortcut for {@code filteredWriteBounds().orderBy()} — the
     * entity attribute a bounded filtered write orders by; never
     * {@code null} when {@link #limit()} is non-{@code null}.
     *
     * @return the ordering attribute, or {@code null}.
     */
    @Nullable
    public String orderBy() {

        return filteredWriteBounds.orderBy();
    }

    /**
     * Shortcut for {@code filteredWriteBounds().missingAsDefault()}
     * — whether {@code null} attributes in a filtered-{@code PUT}
     * template keep the row's current value.
     *
     * @return {@code true} for {@code Prefer: missing=default}.
     */
    public boolean missingAsDefault() {

        return filteredWriteBounds.missingAsDefault();
    }
}
