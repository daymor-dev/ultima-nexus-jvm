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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.Objects;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Bridges the framework's {@link TenantContext} onto the cache layer's
 * {@link TenantContextAccessor} SPI.
 *
 * <p>
 * The cache module ships a tenant-aware {@code CacheKeyGenerator} that
 * prefixes keys with the current tenant whenever a
 * {@link TenantContextAccessor} bean is present and
 * {@code ultima-nexus.cache.tenant.enabled} is set, but ships no
 * built-in accessor — tenant identification is application-specific.
 * Once multi-tenancy is enabled, the framework <em>is</em> the
 * application-specific source: this adapter publishes the
 * {@code TenantContext} the tenant filter populates as that accessor,
 * so tenant-prefixed keys for code that uses the cache module's
 * {@code EntityCache} port activate without the application writing its
 * own accessor bean. The generated {@code @Cached} service caches do not
 * use these keys; they are refused for a {@code @TenantScoped} entity.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantContextAccessor
 * @see    TenantContext
 * @since  0.9.0
 */
public final class TenantContextAccessorAdapter implements TenantContextAccessor {

    /** The per-thread tenant holder read on each cache lookup. */
    private final TenantContext tenantContext;

    /**
     * Creates an accessor delegating to {@code tenantContext}.
     *
     * @param tenantContext the per-thread tenant holder to read.
     */
    public TenantContextAccessorAdapter(final TenantContext tenantContext) {

        this.tenantContext = Objects.requireNonNull(tenantContext, "tenantContext");
    }

    @Override
    public Optional<Object> currentTenant() {

        return tenantContext.getCurrentTenant();
    }
}
