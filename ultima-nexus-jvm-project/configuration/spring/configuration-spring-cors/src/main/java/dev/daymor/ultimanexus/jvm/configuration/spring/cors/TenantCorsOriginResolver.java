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

package dev.daymor.ultimanexus.jvm.configuration.spring.cors;

import java.util.List;
import java.util.Optional;

/**
 * Resolves the CORS allowed-origins for a single tenant.
 *
 * <p>
 * Per-tenant CORS confines each tenant's browser clients to that
 * tenant's own origins instead of one application-wide allow-list. The
 * framework ships a static, properties-backed implementation
 * ({@code ultima-nexus.cors.tenant.origins.<tenant>}); an application
 * whose tenant origins live in a database or a tenant registry supplies
 * its own bean, which the framework wraps in a cache and consults on
 * every cross-origin request.
 * </p>
 *
 * <p>
 * A resolver that returns an empty {@link Optional} for a tenant signals
 * "no tenant-specific policy" — the request falls back to the
 * application-wide origin list, exactly as an untenanted request does.
 * </p>
 *
 * {@snippet :
 *
 * TenantCorsOriginResolver resolver = tenant -> Optional.ofNullable(originsByTenant.get(tenant));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantAwareCorsConfigurationSource
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantCorsOriginResolver {

    /**
     * Returns the allowed origins for {@code tenant}, or an empty
     * {@link Optional} when the tenant has no tenant-specific policy.
     *
     * @param  tenant The tenant identifier to resolve origins for.
     * @return        the tenant's allowed origins, or empty when none
     *                are configured for it.
     */
    Optional<List<String>> originsFor(String tenant);
}
