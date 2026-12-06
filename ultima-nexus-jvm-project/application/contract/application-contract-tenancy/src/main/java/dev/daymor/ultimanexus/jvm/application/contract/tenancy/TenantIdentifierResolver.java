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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.Optional;

/**
 * Vendor-neutral strategy that extracts the tenant identifier from an
 * inbound request carrier.
 *
 * <p>
 * Implementations decide <em>where</em> in the request the tenant lives —
 * a header, a sub-domain — by reading the
 * {@link TenantResolutionSource}. The framework's tenant filter invokes
 * the resolver once per request and binds the result into the
 * {@link TenantContext}; a request the resolver cannot attribute to a
 * tenant (empty result) runs with no tenant bound, and a store confining
 * rows by tenant refuses it. A resolver runs before the request is
 * authenticated; a tenant taken from the caller's token is resolved by
 * the claim mode instead (see {@link TokenTenant}).
 * </p>
 *
 * <p>
 * Applications may replace the framework's header resolver
 * with their own bean to implement a bespoke scheme (sub-domain
 * routing, a tenant lookup table) without touching the filter or the
 * context.
 * </p>
 *
 * {@snippet :
 *
 * TenantIdentifierResolver resolver = source -> Optional.ofNullable(source.header("X-Tenant-Id"));
 *
 * Optional<String> tenant = resolver.resolve(requestSource);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContext
 * @see    TenantResolutionSource
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantIdentifierResolver {

    /**
     * Resolves the tenant identifier carried by {@code source}, or an
     * empty {@link Optional} when the request carries no tenant.
     *
     * @param  source The inbound request carrier to read from.
     * @return        the resolved tenant identifier, or empty when the
     *                request carries none.
     */
    Optional<String> resolve(TenantResolutionSource source);
}
