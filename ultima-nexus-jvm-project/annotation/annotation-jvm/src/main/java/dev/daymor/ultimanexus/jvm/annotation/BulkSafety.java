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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Safety enforcement level for a bulk-write protection knob.
 *
 * <p>
 * The framework exposes two protections that the user can dial
 * up or down independently per entity: requiring an explicit
 * filter on otherwise-unfiltered writes
 * ({@code @Bulk(filterRequiredPolicy = ...)}, surfaced at runtime
 * as {@code BulkLimits.filterRequiredPolicyByOp()}) and requiring
 * an {@code Idempotency-Key} header on bulk requests
 * ({@code @Bulk(idempotencyRequired = ...)}, surfaced as
 * {@code BulkLimits.idempotencyRequiredPolicy()}). Each
 * protection accepts one of these enforcement levels.
 * </p>
 *
 * <p>
 * The framework does not pick one safety posture for every user
 * — internal admin tools have legitimately different needs from
 * public APIs. Defaults are conservative ({@code ENFORCE} for
 * the unfiltered DELETE case), but every default is overridable
 * per-entity on the annotation and globally via the
 * {@code ultima-nexus.bulk.*} runtime properties.
 * </p>
 *
 * {@snippet :
 * // Public API: enforce both protections, reject unsafe requests with 422
 * @Bulk(filterRequiredPolicy = BulkSafety.ENFORCE, idempotencyRequired = BulkSafety.ENFORCE)
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Internal admin: turn off enforcement, accept the operational risk
 * @Bulk(filterRequiredPolicy = BulkSafety.OFF, idempotencyRequired = BulkSafety.OFF)
 * public record DevSeed(@Nullable UUID id, String label) {}
 *
 * // Mixed: warn-but-allow on filter, enforce idempotency
 * @Bulk(filterRequiredPolicy = BulkSafety.WARN, idempotencyRequired = BulkSafety.ENFORCE)
 * public record Order(@Nullable UUID id, BigDecimal total) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Bulk
 * @since  0.9.0
 */
public enum BulkSafety {

    /**
     * Defer to the global runtime configuration.
     *
     * <p>
     * The annotation default — leaves the decision to the
     * application's {@code ultima-nexus.bulk.*} property values.
     * Choose this when an entity should track the organisation's
     * default policy rather than locking in its own. (The
     * resolved {@code BulkLimits} a service sees never carries
     * {@code INHERIT}; it is replaced by the effective value
     * during configuration resolution.)
     * </p>
     */
    INHERIT,

    /**
     * Disable the protection entirely.
     *
     * <p>
     * No request validation is performed; the unsafe request is
     * accepted as-is. Appropriate for trusted internal admin
     * tools where the operational risk is understood and the
     * convenience matters more than the safeguard.
     * </p>
     */
    OFF,

    /**
     * Allow the request but log a warning.
     *
     * <p>
     * The request proceeds normally. The server emits a WARN-level
     * log entry naming the entity, the missing protection, and the
     * caller (when authentication is configured). Useful when
     * operators want to audit existing callers before flipping to
     * {@link #ENFORCE} — the protection logs but does not yet
     * reject.
     * </p>
     */
    WARN,

    /**
     * Reject the request with HTTP 422 Unprocessable Entity.
     *
     * <p>
     * The framework returns an {@code application/problem+json}
     * (RFC 7807) response naming the violated protection and the
     * documented escape hatch (e.g. {@code ?confirmEmpty=true} for
     * missing-filter rejects). The persistence layer is never
     * reached. This is the right level for any externally-exposed
     * API.
     * </p>
     */
    ENFORCE
}
