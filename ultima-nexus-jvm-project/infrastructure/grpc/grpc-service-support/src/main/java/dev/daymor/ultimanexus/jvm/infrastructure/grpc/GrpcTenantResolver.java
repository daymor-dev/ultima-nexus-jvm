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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.Objects;

import io.grpc.Metadata;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;

/**
 * Decides the tenant a gRPC call runs as, from the call's metadata or from the caller its authentication
 * established.
 *
 * <p>
 * The two strategies match the HTTP transport's:
 * </p>
 * <ul>
 * <li>{@link #header(TenantIdentifierResolver)} — the application's tenant resolver reads the call's metadata as
 * request headers; a call naming no tenant runs with none bound;</li>
 * <li>{@link #token(SecurityContextAccessor, String, String)} — the tenant is the one the authenticated caller's
 * validated token names, never one the call's metadata names.</li>
 * </ul>
 *
 * {@snippet :
 *
 * GrpcTenantResolver resolver = GrpcTenantResolver.token(securityContextAccessor, "tenant_id", "X-Tenant-Id");
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcTenantInterceptor
 * @since  0.9.0
 */
@FunctionalInterface
public interface GrpcTenantResolver {

    /**
     * Decides the tenant of a call.
     *
     * @param  headers the call's metadata.
     * @return         the tenant the call runs as.
     */
    GrpcTenant resolve(Metadata headers);

    /**
     * Returns the strategy reading the tenant from the call's metadata through the application's tenant resolver.
     *
     * {@snippet :
     *
     * GrpcTenantResolver resolver = GrpcTenantResolver.header(new HeaderTenantIdentifierResolver("X-Tenant-Id"));
     * }
     *
     * @param  resolver the application's tenant resolver.
     * @return          the strategy.
     */
    static GrpcTenantResolver header(final TenantIdentifierResolver resolver) {

        Objects.requireNonNull(resolver, "resolver");
        return headers -> resolver.resolve(new MetadataTenantResolutionSource(headers))
            .<GrpcTenant>map(GrpcTenant.Bound::new)
            .orElseGet(GrpcTenant.Unbound::new);
    }

    /**
     * Returns the strategy reading the tenant from the authenticated caller's validated token.
     *
     * <p>
     * It reads the caller the call's authentication established, so the interceptor applying it runs after
     * authentication. The rule, the same as the HTTP transport's under claim resolution:
     * </p>
     * <ul>
     * <li>nobody authenticated — no tenant is bound, whatever the metadata names; the security policy already
     * decided the procedure may run anonymously, and a tenant-scoped store refuses it rather than widening the
     * read;</li>
     * <li>an authenticated caller whose token names no single tenant is refused
     * ({@value GrpcTenant.Refused#TENANT_CLAIM_REQUIRED});
     * a tenant the metadata names is never taken in its place;</li>
     * <li>a tenant header that disagrees with the token is refused ({@value GrpcTenant.Refused#TENANT_MISMATCH});</li>
     * <li>otherwise the token's tenant is bound.</li>
     * </ul>
     *
     * <p>
     * A claim names a tenant when it is non-blank text or a number; a list or an object names none.
     * </p>
     *
     * {@snippet :
     *
     * GrpcTenantResolver resolver = GrpcTenantResolver.token(securityContextAccessor, "tenant_id", "X-Tenant-Id");
     * }
     *
     * @param  callers    the accessor exposing the authenticated caller.
     * @param  claimName  the claim naming the tenant.
     * @param  headerName the header a caller may name a tenant in; it must agree with the token.
     * @return            the strategy.
     */
    static GrpcTenantResolver token(
        final SecurityContextAccessor callers, final String claimName, final String headerName) {

        Objects.requireNonNull(callers, "callers");
        Objects.requireNonNull(claimName, "claimName");
        Objects.requireNonNull(headerName, "headerName");
        return headers -> GrpcTenant.ofToken(callers.currentPrincipal().map(Principal::claims).orElse(null), claimName,
            new MetadataTenantResolutionSource(headers).header(headerName));
    }
}
