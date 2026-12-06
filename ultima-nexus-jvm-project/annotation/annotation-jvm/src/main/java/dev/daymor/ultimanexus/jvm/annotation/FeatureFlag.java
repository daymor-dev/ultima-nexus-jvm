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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Gates a generated capability behind a named feature flag, so it can be
 * switched off in a running system without a redeploy.
 *
 * <p>
 * Placed on a {@code @GenerateStack} entity the flag governs every
 * generated operation of that entity — its endpoints on every transport,
 * its frontend affordances, and its typed-client methods. Placed on one
 * business action it governs that action alone and overrides any
 * entity-level flag for it.
 * </p>
 *
 * <p>
 * The annotation names the flag; it never carries the rule. Whether the
 * flag is on, which tenants it covers, and how far its rollout has
 * progressed all live in configuration under
 * {@code ultima-nexus.feature-flags.flags.<name>}, because a developer
 * decides <em>which</em> capability is gated while an operator decides
 * <em>whether</em> it is on in each environment. Naming a flag with no
 * configured rule is a compile-time error, so a typo cannot silently
 * leave a capability permanently on.
 * </p>
 *
 * <p>
 * A caller who reaches a gated operation while its flag is off is told
 * the operation does not exist rather than that it is forbidden: a
 * disabled capability is not an authorisation failure, and announcing
 * that a hidden feature exists would disclose unreleased work.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistJpa
 * @FeatureFlag("new-checkout")
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.CLASS)
public @interface FeatureFlag {

    /**
     * The name of the flag that governs the annotated target.
     *
     * <p>
     * Must match a flag declared under
     * {@code ultima-nexus.feature-flags.flags}; an unmatched name fails
     * the build rather than defaulting to on.
     * </p>
     *
     * @return the flag name
     */
    String value();

    /**
     * The decision applied when the flag cannot be evaluated because no
     * rule defines it at runtime or the backend is unreachable.
     *
     * <p>
     * Defaults to {@code false} — a gated capability stays closed when
     * its rule is unknown. An unreleased feature that fails open during
     * a flag-backend outage would expose exactly the work the flag was
     * added to hide, so opening by default is opt-in per flag and
     * appropriate only when the gated path is the safer one.
     * </p>
     *
     * @return the fallback decision (default {@code false})
     */
    boolean fallback() default false;

    /**
     * Whether the flag is evaluated against the caller's tenant.
     *
     * <p>
     * When {@code true} the resolved tenant is supplied as both the
     * scope and the rollout-bucketing identity, so a tenant allow-list
     * applies and a partial rollout admits whole tenants rather than
     * scattered requests within them. Requires the tenancy support to be
     * active; without a resolvable tenant a flag confined to named
     * tenants evaluates closed.
     * </p>
     *
     * @return whether tenant-scoped evaluation applies (default
     *         {@code true})
     */
    boolean tenantAware() default true;
}
