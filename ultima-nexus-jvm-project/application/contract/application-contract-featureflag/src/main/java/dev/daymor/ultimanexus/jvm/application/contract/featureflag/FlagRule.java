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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * What one named flag means — the operator-owned half of a flag.
 *
 * <p>
 * A flag has two owners with different questions. A developer decides
 * <em>which</em> capability is gated and names the flag in source; an
 * operator decides <em>whether</em> it is on, for whom, and how far the
 * rollout has progressed, and changes that per environment without a
 * recompile. This record is the operator's half, so the same annotated
 * code runs everywhere while the rule differs between dev and
 * production.
 * </p>
 *
 * <p>
 * The three conditions compose as a narrowing chain: a disabled flag is
 * off for everyone; an enabled flag restricted to tenants is off outside
 * them; and a rollout percentage below {@code 100} then admits only the
 * matching slice of the remaining subjects.
 * </p>
 *
 * {@snippet :
 *
 * FlagRule offEverywhere = FlagRule.off();
 *
 * FlagRule pilot = new FlagRule(true, Set.of("acme", "globex"), 100);
 *
 * FlagRule quarterRollout = new FlagRule(true, Set.of(), 25);
 * }
 *
 * @param  enabled           whether the flag is on before tenant and
 *                           rollout narrowing.
 * @param  tenants           the tenants the flag is confined to, empty
 *                           for all tenants.
 * @param  rolloutPercentage the percentage of subjects admitted,
 *                           {@code 0..100}.
 * @author                   Malcolm Rozé
 * @see                      FeatureFlagPort
 * @see                      FlagContext
 * @since                    0.9.0
 */
public record FlagRule(boolean enabled, Set<String> tenants, int rolloutPercentage) {

    /** The highest meaningful rollout percentage — the whole audience. */
    public static final int FULL_ROLLOUT = 100;

    /**
     * Creates a rule, rejecting a percentage outside {@code 0..100}.
     *
     * <p>
     * Tenant iteration order is preserved so a rule rendered into a
     * diagnostic or a managed-backend payload reads the way the operator
     * wrote it.
     * </p>
     *
     * @param  enabled                  whether the flag is on before
     *                                  tenant and rollout narrowing.
     * @param  tenants                  the tenants the flag is confined
     *                                  to, empty for all tenants.
     * @param  rolloutPercentage        the percentage of subjects
     *                                  admitted, {@code 0..100}.
     * @throws IllegalArgumentException when the percentage is outside
     *                                  {@code 0..100}.
     */
    public FlagRule {

        Objects.requireNonNull(tenants, "tenants");

        if (rolloutPercentage < 0 || rolloutPercentage > FULL_ROLLOUT) {

            throw new IllegalArgumentException(
                "rolloutPercentage must be between 0 and " + FULL_ROLLOUT + " but was " + rolloutPercentage);
        }
        tenants = Collections.unmodifiableSet(new LinkedHashSet<>(tenants));
    }

    /**
     * Creates a rule that is on for every tenant and every subject.
     *
     * @return the rule.
     */
    public static FlagRule on() {

        return new FlagRule(true, Set.of(), FULL_ROLLOUT);
    }

    /**
     * Creates a rule that is off for everyone.
     *
     * @return the rule.
     */
    public static FlagRule off() {

        return new FlagRule(false, Set.of(), FULL_ROLLOUT);
    }

    /**
     * Indicates whether this rule confines the flag to named tenants.
     *
     * @return {@code true} when a tenant allow-list applies.
     */
    public boolean isTenantScoped() {

        return !tenants.isEmpty();
    }

    /**
     * Indicates whether this rule admits only part of its audience.
     *
     * @return {@code true} when a partial rollout applies.
     */
    public boolean isPartialRollout() {

        return rolloutPercentage < FULL_ROLLOUT;
    }

    /**
     * Indicates whether the named tenant is admitted by this rule.
     *
     * <p>
     * A subject carrying no tenant is admitted only by a rule with no
     * allow-list: a flag confined to named tenants must not leak to a
     * caller whose tenant could not be resolved.
     * </p>
     *
     * @param  tenant the tenant to test, or {@code null} when the
     *                subject carries no tenant.
     * @return        {@code true} when the tenant passes the allow-list.
     */
    public boolean admitsTenant(final @Nullable String tenant) {

        return tenants.isEmpty() || (tenant != null && tenants.contains(tenant));
    }
}
