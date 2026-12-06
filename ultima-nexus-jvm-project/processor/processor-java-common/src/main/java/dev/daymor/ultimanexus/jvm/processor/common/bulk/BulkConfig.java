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

package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;

/**
 * Resolved per-entity bulk-write configuration extracted from
 * {@code @Bulk}.
 *
 * <p>
 * Captures the knobs the annotation exposes — the enabled
 * operation set, the default transaction strategy, the per-request
 * item and affected-row caps, the per-entity policy overrides for
 * the two safety knobs ({@code filterRequiredPolicy} and
 * {@code idempotencyRequired} grouped into {@link BulkSafetyPolicies}),
 * and whether the entity opts into the {@code ?dryRun=true}
 * preview switch. Generators consume this record to decide which
 * controllers / repository fragments to emit and which
 * {@code @Override} hooks to thread through.
 * </p>
 *
 * <p>
 * One additional flag — {@link #cascadingRelationships()} — is
 * computed by the resolver rather than read from the annotation.
 * It captures whether any of the entity's {@code @Relationship}
 * declarations use a cascade type from the {@code REMOVE} / {@code ALL}
 * families or set {@code orphanRemoval = true} on a collection-valued
 * relationship. Filtered-write codegen consults the flag to pick
 * the safe O(rows) {@code findAll + saveAll / deleteAll} path
 * when JPA's single-statement {@code CriteriaUpdate} /
 * {@code CriteriaDelete} would silently bypass cascade processing.
 * </p>
 *
 * <p>
 * Resolved only when the entity carries {@code @Bulk}; for
 * entities that don't, callers fall back to {@link #disabled()},
 * which has an empty operation set and short-circuits every
 * bulk-codegen branch.
 * </p>
 *
 * {@snippet :
 *
 * BulkConfig disabled = BulkConfig.disabled();
 *
 * BulkConfig defaults = BulkConfig.defaults();
 *
 * BulkConfig custom
 *     = new BulkConfig(EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.DELETE_FILTERED), BulkStrategy.ALL_OR_NOTHING,
 *         MAX_ITEMS, MAX_AFFECTED, new BulkSafetyPolicies(BulkSafety.ENFORCE, BulkSafety.ENFORCE), false, true);
 *
 * if (custom.enabled()) {
 *
 *     // emit bulk surface
 * }
 * }
 *
 * @param  operations             the immutable set of bulk
 *                                operations the entity opts into;
 *                                empty when bulk is disabled.
 * @param  defaultStrategy        the default transaction strategy
 *                                for body-driven bulk operations;
 *                                honoured only when at least one
 *                                body-driven operation is in
 *                                {@code operations}.
 * @param  maxItemsPerRequest     the per-entity body-driven item-cap
 *                                override; a negative value defers
 *                                to the global runtime property.
 * @param  maxAffectedRows        the per-entity predicate-driven
 *                                affected-row cap override; a
 *                                negative value defers to the
 *                                global runtime property.
 * @param  safety                 the per-entity safety-policy
 *                                overrides (filter-required +
 *                                idempotency-required); inherit-all
 *                                defers both to runtime config.
 * @param  dryRunEnabled          {@code true} when the entity
 *                                accepts {@code ?dryRun=true} on
 *                                its bulk endpoints.
 * @param  cascadingRelationships {@code true} when the entity
 *                                declares at least one
 *                                {@code @Relationship} with a
 *                                cascade type from the
 *                                {@code REMOVE} / {@code ALL}
 *                                families or
 *                                {@code orphanRemoval = true} on
 *                                a collection-valued relationship.
 *                                Drives the filtered-write
 *                                fallback to the
 *                                load-then-mutate path.
 * @author                        Malcolm Rozé
 * @see                           dev.daymor.ultimanexus.jvm.annotation.Bulk
 * @see                           BulkSafetyPolicies
 * @since                         0.9.0
 */
public record BulkConfig(
    Set<BulkOperation> operations, BulkStrategy defaultStrategy, int maxItemsPerRequest, int maxAffectedRows,
    BulkSafetyPolicies safety, boolean dryRunEnabled, boolean cascadingRelationships) {

    /** The shared disabled-bulk configuration returned by {@link #disabled()}. */
    private static final BulkConfig DISABLED = new BulkConfig(EnumSet.noneOf(BulkOperation.class), BulkStrategy.PARTIAL,
        -1, -1, BulkSafetyPolicies.inheritAll(), true, false);

    /** The shared bare-annotation default configuration returned by {@link #defaults()}. */
    private static final BulkConfig DEFAULTS
        = new BulkConfig(
            EnumSet.of(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
                BulkOperation.DELETE_FILTERED),
            BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);

    /**
     * Canonical constructor performing null-validation and
     * defensively copying the operation set so the record stays
     * immutable.
     */
    public BulkConfig {

        Objects.requireNonNull(operations, "operations");
        Objects.requireNonNull(defaultStrategy, "defaultStrategy");
        Objects.requireNonNull(safety, "safety");

        if (operations.isEmpty()) {

            operations = Collections.unmodifiableSet(EnumSet.noneOf(BulkOperation.class));
        } else {

            operations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    /**
     * Returns the disabled-bulk configuration. Use this when an
     * entity carries no {@code @Bulk} annotation — the empty
     * operation set short-circuits every bulk-codegen branch.
     *
     * @return the shared disabled {@code BulkConfig}.
     */
    public static BulkConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns the framework's bare-annotation default
     * configuration — the safe public-API operation set
     * ({@link BulkOperation#SAVE_ALL} plus the three
     * {@code *_FILTERED} variants), {@link BulkStrategy#PARTIAL}
     * default strategy, both caps inheriting from runtime config,
     * both safety knobs inheriting from runtime config, dry-run
     * enabled, and cascading-relationships defaulting to
     * {@code false}.
     *
     * <p>
     * Used by the resolver whenever an entity carries
     * {@code @Bulk} with no explicit attributes, before the
     * cascade-detection flag is overwritten with the value
     * computed from the entity's relationship metadata.
     * </p>
     *
     * @return the shared default {@code BulkConfig}.
     */
    public static BulkConfig defaults() {

        return DEFAULTS;
    }

    /**
     * Returns whether the bulk-write surface is enabled for the
     * entity (i.e. at least one operation is selected).
     *
     * @return {@code true} when {@link #operations()} is
     *         non-empty.
     */
    public boolean enabled() {

        return !operations.isEmpty();
    }

    /**
     * Returns whether the entity opts into at least one
     * body-driven bulk operation
     * ({@link BulkOperation#SAVE_ALL},
     * {@link BulkOperation#UPDATE_ALL},
     * {@link BulkOperation#PATCH_ALL},
     * {@link BulkOperation#DELETE_ALL_BY_ID}, or
     * {@link BulkOperation#DELETE_ALL}). Drives whether the
     * envelope-bulk controller surface needs to be emitted.
     *
     * @return {@code true} when at least one body-driven bulk
     *         operation is selected.
     */
    public boolean hasBodyDrivenOperations() {

        return operations.contains(BulkOperation.SAVE_ALL)
            || operations.contains(BulkOperation.UPDATE_ALL)
            || operations.contains(BulkOperation.PATCH_ALL)
            || operations.contains(BulkOperation.DELETE_ALL_BY_ID)
            || operations.contains(BulkOperation.DELETE_ALL);
    }

    /**
     * Returns whether the entity opts into at least one
     * predicate-driven bulk operation
     * ({@link BulkOperation#UPDATE_FILTERED},
     * {@link BulkOperation#PATCH_FILTERED}, or
     * {@link BulkOperation#DELETE_FILTERED}). Drives whether the
     * filtered-write controller surface needs to be emitted and
     * whether {@code @Queryable(filterable = true)} is required
     * on the same record.
     *
     * @return {@code true} when at least one
     *         predicate-driven bulk operation is selected.
     */
    public boolean hasFilteredOperations() {

        return operations.contains(BulkOperation.UPDATE_FILTERED)
            || operations.contains(BulkOperation.PATCH_FILTERED)
            || operations.contains(BulkOperation.DELETE_FILTERED);
    }

    /**
     * Returns whether the entity declares at least one runtime
     * safety override on its {@code @Bulk} annotation — a positive
     * {@link #maxItemsPerRequest()}, a positive
     * {@link #maxAffectedRows()}, or a {@link #safety()} knob other
     * than {@link BulkSafety#INHERIT}.
     *
     * <p>
     * When this is {@code false}, the generated controller's
     * {@code getBulkProperties()} returns the injected
     * application-wide configuration verbatim; when {@code true} it
     * layers these overrides on top.
     * </p>
     *
     * @return {@code true} when any per-entity safety override
     *         applies.
     */
    public boolean hasSafetyOverrides() {

        return maxItemsPerRequest > 0
            || maxAffectedRows > 0
            || safety.filterRequired() != BulkSafety.INHERIT
            || safety.idempotencyRequired() != BulkSafety.INHERIT;
    }
}
