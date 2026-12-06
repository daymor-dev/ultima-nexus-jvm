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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;

/**
 * Per-entity safety-policy overrides for the two bulk-write
 * protections.
 *
 * <p>
 * Grouped into a separate record so the parent {@link BulkConfig}
 * stays within the framework's seven-component cap. Both knobs
 * default to {@link BulkSafety#INHERIT} which defers to the
 * runtime configuration in {@code ultima-nexus.bulk.safety.*}.
 * </p>
 *
 * @param  filterRequired      the per-entity policy for the
 *                             unfiltered-write filter-required
 *                             protection.
 * @param  idempotencyRequired the per-entity policy for the
 *                             {@code Idempotency-Key} header
 *                             protection.
 * @author                     Malcolm Rozé
 * @see                        BulkConfig
 * @since                      0.9.0
 */
public record BulkSafetyPolicies(BulkSafety filterRequired, BulkSafety idempotencyRequired) {

    /** The shared inherit-everything policy returned by {@link #inheritAll()}. */
    private static final BulkSafetyPolicies INHERIT_ALL
        = new BulkSafetyPolicies(BulkSafety.INHERIT, BulkSafety.INHERIT);

    /** Canonical constructor performing null-validation. */
    public BulkSafetyPolicies {

        Objects.requireNonNull(filterRequired, "filterRequired");
        Objects.requireNonNull(idempotencyRequired, "idempotencyRequired");
    }

    /**
     * Returns the inherit-everything policy — both knobs deferring
     * to the runtime configuration.
     *
     * @return the shared inherit-everything policy.
     */
    public static BulkSafetyPolicies inheritAll() {

        return INHERIT_ALL;
    }
}
