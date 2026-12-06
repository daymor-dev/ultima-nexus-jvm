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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Builds the evaluation subject for the caller currently being served.
 *
 * <p>
 * Reads the active tenant from the neutral {@link TenantContext} so a
 * gated operation does not have to thread a tenant through its
 * signature, and uses it as the rollout-bucketing identity — which makes
 * a partial rollout admit whole tenants rather than a random scatter of
 * requests inside them, the behaviour an operator staging a release
 * expects.
 * </p>
 *
 * <p>
 * When no tenancy support is installed, or no tenant is bound to the
 * current unit of work, the subject carries no tenant. A rule confined
 * to named tenants then evaluates closed rather than open, so an
 * unresolved tenant can never widen a flag's audience.
 * </p>
 *
 * {@snippet :
 *
 * TenantFlagContextFactory factory = new TenantFlagContextFactory(tenantContext);
 *
 * FlagContext context = factory.current();
 *
 * boolean enabled = featureFlags.isEnabled("new-checkout", context);
 * }
 *
 * @author Malcolm Rozé
 * @see    FlagContext
 * @see    TenantContext
 * @since  0.9.0
 */
public class TenantFlagContextFactory {

    /** The tenant seam, or {@code null} when tenancy is not installed. */
    private final @Nullable TenantContext tenantContext;

    /**
     * Creates a factory over the application's tenant seam.
     *
     * @param tenantContext the tenant seam, or {@code null} when
     *                      tenancy support is absent.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The TenantContext is a Spring-managed singleton; storing the shared reference is the "
            + "intended wiring, not a representation exposure.")
    public TenantFlagContextFactory(final @Nullable TenantContext tenantContext) {

        this.tenantContext = tenantContext;
    }

    /**
     * Builds the evaluation subject for the current unit of work.
     *
     * @return the subject, tenant-less when no tenant is bound.
     */
    public FlagContext current() {

        if (tenantContext == null) {

            return FlagContext.EMPTY;
        }
        return tenantContext.getCurrentTenant()
            .map(Object::toString)
            .map(FlagContext::forTenant)
            .orElse(FlagContext.EMPTY);
    }

    /**
     * Builds the evaluation subject for an explicit subject identity,
     * keeping the resolved tenant as the scope.
     *
     * @param  targetKey the subject's stable identity.
     * @return           the subject.
     */
    public FlagContext forKey(final String targetKey) {

        Objects.requireNonNull(targetKey, "targetKey");
        return FlagContext.builder().targetingKey(targetKey).tenant(currentTenantOrNull()).build();
    }

    private @Nullable String currentTenantOrNull() {

        if (tenantContext == null) {

            return null;
        }
        return tenantContext.getCurrentTenant().map(Object::toString).orElse(null);
    }
}
