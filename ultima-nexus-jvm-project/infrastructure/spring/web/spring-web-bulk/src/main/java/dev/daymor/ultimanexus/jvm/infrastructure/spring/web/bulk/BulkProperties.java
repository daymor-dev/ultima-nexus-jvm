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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;

/**
 * Resolved runtime configuration for the bulk and filtered-write
 * surface.
 *
 * <p>
 * Instances of this record are constructed by Spring Boot when
 * binding {@code ultima-nexus.bulk.*} application properties.
 * Defaults are conservative — {@code DELETE_*} writes require an
 * explicit filter ({@code ENFORCE}), {@code UPDATE_*} /
 * {@code PATCH_*} writes warn ({@code WARN}), {@code SAVE_ALL}
 * never (a create cannot accidentally affect the wrong rows), and
 * no operation requires an {@code Idempotency-Key} by default:
 * </p>
 * <ul>
 * <li>{@code defaultStrategy = PARTIAL} — body-driven bulk runs
 * each item in its own transaction unless the request sends
 * {@code Prefer: tx=…} or the entity overrides it via
 * {@code @Bulk(defaultStrategy = ...)}.</li>
 * <li>{@code defaultStrictHandling = false} — malformed items are
 * skipped rather than failing the whole request, unless the
 * request sends {@code Prefer: handling=strict}.</li>
 * <li>{@code pathSegment = "bulk"} — the body-driven sub-path is
 * {@code /entities/bulk}; the filtered-write surface lives on the
 * collection path itself with a query string.</li>
 * <li>{@code multiStatusCode = 207} — the HTTP status for a
 * body-driven partial success; set {@code 200} for clients that
 * reject {@code 207}.</li>
 * <li>{@code safetyPolicies} — the {@link BulkSafetyPolicies}
 * carrying the item-count cap, the affected-row cap, the
 * per-operation filter-required policy, and the
 * idempotency-required policy.</li>
 * <li>{@code dryRunEnabled = true} — whether {@code ?dryRun=true} /
 * {@code Prefer: tx=rollback} is honoured.</li>
 * </ul>
 *
 * {@snippet lang=properties :
 * ultima-nexus.bulk.default-strategy        = PARTIAL
 * ultima-nexus.bulk.path-segment            = bulk
 * ultima-nexus.bulk.multi-status-code       = 207
 * ultima-nexus.bulk.safety.max-items-per-request = 100
 * ultima-nexus.bulk.safety.max-affected-rows     = 10000
 * }
 *
 * @param  defaultStrategy       the transaction strategy used when
 *                               neither the request nor
 *                               {@code @Bulk} overrides it; never
 *                               {@code null}.
 * @param  defaultStrictHandling whether validation handling is
 *                               strict ({@code true}) or lenient
 *                               ({@code false}) when the request
 *                               omits {@code Prefer: handling=…}.
 * @param  pathSegment           the body-driven sub-path segment
 *                               (default {@code bulk}); never
 *                               blank.
 * @param  multiStatusCode       the HTTP status for a body-driven
 *                               partial success ({@code 207} or
 *                               {@code 200}).
 * @param  safetyPolicies        the resolved caps and escalation
 *                               policies; never {@code null}.
 * @param  dryRunEnabled         whether {@code ?dryRun} /
 *                               {@code Prefer: tx=rollback} is
 *                               honoured.
 * @author                       Malcolm Rozé
 * @see                          BulkSafetyPolicies
 * @see                          BulkLimits
 * @since                        0.9.0
 */
public record BulkProperties(
    BulkStrategy defaultStrategy, boolean defaultStrictHandling, String pathSegment, int multiStatusCode,
    BulkSafetyPolicies safetyPolicies, boolean dryRunEnabled) {

    /** Default body-driven item-count cap. */
    public static final int DEFAULT_MAX_ITEMS = 100;

    /** Hard upper bound on the body-driven item-count cap regardless of configuration. */
    public static final int ITEM_CAP_CEILING = 1000;

    /** Default filtered-write affected-row cap. */
    public static final int DEFAULT_MAX_AFFECTED_ROWS = 10_000;

    /** Default body-driven sub-path segment. */
    public static final String DEFAULT_PATH_SEGMENT = "bulk";

    /** HTTP status returned for a body-driven partial success by default. */
    public static final int DEFAULT_MULTI_STATUS_CODE = 207;

    /** The only alternative to the default partial-success status: plain {@code 200 OK}. */
    public static final int ALTERNATE_MULTI_STATUS_CODE = 200;

    /**
     * Canonical constructor validating bounds and defaulting null
     * collaborators.
     *
     * @throws NullPointerException     when {@code defaultStrategy},
     *                                  {@code pathSegment}, or
     *                                  {@code safetyPolicies} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when {@code pathSegment} is
     *                                  blank, or {@code multiStatusCode}
     *                                  is not {@value #DEFAULT_MULTI_STATUS_CODE}
     *                                  or {@value #ALTERNATE_MULTI_STATUS_CODE}.
     */
    public BulkProperties {

        Objects.requireNonNull(defaultStrategy, "defaultStrategy");
        Objects.requireNonNull(pathSegment, "pathSegment");
        Objects.requireNonNull(safetyPolicies, "safetyPolicies");

        if (pathSegment.isBlank()) {

            throw new IllegalArgumentException("pathSegment must not be blank");
        }

        if (multiStatusCode != DEFAULT_MULTI_STATUS_CODE && multiStatusCode != ALTERNATE_MULTI_STATUS_CODE) {

            throw new IllegalArgumentException("multiStatusCode must be "
                + DEFAULT_MULTI_STATUS_CODE
                + " or "
                + ALTERNATE_MULTI_STATUS_CODE
                + ", but was "
                + multiStatusCode);
        }
    }

    /**
     * Returns the default configuration: {@code PARTIAL} / lenient
     * / {@code /bulk} / {@code 207} / {@value #DEFAULT_MAX_ITEMS}
     * items / {@value #DEFAULT_MAX_AFFECTED_ROWS} rows /
     * {@code DELETE_*} filter-{@code ENFORCE} /
     * {@code UPDATE_*}+{@code PATCH_*} filter-{@code WARN} / no
     * idempotency requirement / dry-run enabled.
     *
     * @return a default {@code BulkProperties}.
     */
    public static BulkProperties defaults() {

        return new BulkProperties(BulkStrategy.PARTIAL, false, DEFAULT_PATH_SEGMENT, DEFAULT_MULTI_STATUS_CODE,
            new BulkSafetyPolicies(DEFAULT_MAX_ITEMS, DEFAULT_MAX_AFFECTED_ROWS, defaultFilterRequiredPolicy(),
                BulkSafety.OFF),
            true);
    }

    /**
     * Projects this configuration onto the layer-neutral
     * {@link BulkLimits} the service receives — the item-count cap
     * (clamped to {@value #ITEM_CAP_CEILING}), the affected-row
     * cap, the per-operation filter-required policy, and the
     * idempotency-required policy.
     *
     * @return the resolved {@code BulkLimits}.
     */
    public BulkLimits toBulkLimits() {

        final int cappedItems = Math.min(safetyPolicies.maxItemsPerRequest(), ITEM_CAP_CEILING);
        return BulkLimits.of(cappedItems, safetyPolicies.maxAffectedRows(), safetyPolicies.filterRequiredPolicyByOp(),
            safetyPolicies.idempotencyRequiredPolicy());
    }

    /**
     * Returns a copy of this configuration with the per-entity
     * {@code @Bulk} safety overrides layered on top of the
     * application-wide values.
     *
     * <p>
     * Each override is "transparent" when it carries the
     * inherit-sentinel: a non-positive cap keeps the configured
     * cap, and {@link BulkSafety#INHERIT} keeps the configured
     * policy. A supplied filter-required policy other than
     * {@code INHERIT} replaces it uniformly for every
     * {@link BulkOperation#isPredicateScoped() predicate-scoped}
     * operation — the {@code @Bulk(filterRequiredPolicy = ...)}
     * attribute is a single value that governs every write that could
     * reach the whole collection; body-driven operations write only
     * what they were sent and carry no such policy. If
     * every override is the inherit-sentinel, {@code this} is
     * returned unchanged.
     * </p>
     *
     * {@snippet :
     *
     * BulkProperties forEntity = applicationWide.withEntityOverrides(200, -1, BulkSafety.ENFORCE, BulkSafety.INHERIT);
     * }
     *
     * @param  maxItems            the per-entity body-driven
     *                             item-count cap, or a non-positive
     *                             value to keep the configured cap.
     * @param  maxAffectedRows     the per-entity filtered-write
     *                             affected-row cap, or a non-positive
     *                             value to keep the configured cap.
     * @param  filterRequired      the per-entity filter-required
     *                             policy applied to every
     *                             predicate-scoped operation,
     *                             or {@link BulkSafety#INHERIT} to
     *                             keep the configured per-operation
     *                             map.
     * @param  idempotencyRequired the per-entity idempotency-required
     *                             policy, or {@link BulkSafety#INHERIT}
     *                             to keep the configured policy.
     * @return                     the entity-scoped configuration, or
     *                             {@code this} when no override
     *                             applies.
     */
    public BulkProperties withEntityOverrides(
        final int maxItems, final int maxAffectedRows, final BulkSafety filterRequired,
        final BulkSafety idempotencyRequired) {

        final boolean overridesItems = maxItems > 0;
        final boolean overridesAffected = maxAffectedRows > 0;
        final boolean overridesFilter = filterRequired != BulkSafety.INHERIT;
        final boolean overridesIdempotency = idempotencyRequired != BulkSafety.INHERIT;

        if (!overridesItems && !overridesAffected && !overridesFilter && !overridesIdempotency) {

            return this;
        }
        int effectiveItems = safetyPolicies.maxItemsPerRequest();

        if (overridesItems) {

            effectiveItems = maxItems;
        }
        int effectiveAffected = safetyPolicies.maxAffectedRows();

        if (overridesAffected) {

            effectiveAffected = maxAffectedRows;
        }
        Map<BulkOperation, BulkSafety> effectiveFilterPolicy = safetyPolicies.filterRequiredPolicyByOp();

        if (overridesFilter) {

            effectiveFilterPolicy = uniformFilterPolicy(filterRequired);
        }
        BulkSafety effectiveIdempotency = safetyPolicies.idempotencyRequiredPolicy();

        if (overridesIdempotency) {

            effectiveIdempotency = idempotencyRequired;
        }
        final BulkSafetyPolicies overridden
            = new BulkSafetyPolicies(effectiveItems, effectiveAffected, effectiveFilterPolicy, effectiveIdempotency);
        return new BulkProperties(defaultStrategy, defaultStrictHandling, pathSegment, multiStatusCode, overridden,
            dryRunEnabled);
    }

    private static Map<BulkOperation, BulkSafety> uniformFilterPolicy(final BulkSafety policy) {

        final Map<BulkOperation, BulkSafety> uniform = new LinkedHashMap<>();

        for (final BulkOperation operation: BulkOperation.values()) {

            if (operation.isPredicateScoped()) {

                uniform.put(operation, policy);
            }
        }
        return uniform;
    }

    private static Map<BulkOperation, BulkSafety> defaultFilterRequiredPolicy() {

        final Map<BulkOperation, BulkSafety> policy = new LinkedHashMap<>();
        policy.put(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE);
        policy.put(BulkOperation.UPDATE_FILTERED, BulkSafety.WARN);
        policy.put(BulkOperation.PATCH_FILTERED, BulkSafety.WARN);
        policy.put(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE);
        return policy;
    }
}
