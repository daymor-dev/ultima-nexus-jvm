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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.Locale;

import io.grpc.Metadata;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.grpc.server.GlobalServerInterceptor;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.configuration.spring.tenancy.TenancyProperties.Resolver;
import dev.daymor.ultimanexus.jvm.infrastructure.grpc.GrpcTenantInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.grpc.GrpcTenantResolver;

/**
 * Wires the tenant binding of the gRPC transport when the application serves gRPC.
 *
 * <p>
 * Isolated behind {@code @ConditionalOnClass} so {@link TenancyAutoConfig} never references a gRPC type directly:
 * an application without a gRPC server still starts. It registers a {@link GrpcTenantInterceptor} as a Spring gRPC
 * global server interceptor, so every procedure of every generated service runs as the call's tenant, selected by
 * {@code ultima-nexus.tenancy.resolver} as on HTTP:
 * </p>
 * <ul>
 * <li>{@code HEADER} (default) — the application's {@link TenantIdentifierResolver} reads the call's metadata, so
 * the configured {@code ultima-nexus.tenancy.header-name} travels as the lower-case metadata key
 * ({@code x-tenant-id} by default);</li>
 * <li>{@code CLAIM} — the tenant is the one the authenticated caller's validated token names in
 * {@code ultima-nexus.tenancy.claim-name}; a disagreeing tenant header, or a token naming no tenant, is refused
 * with {@code PERMISSION_DENIED}.</li>
 * </ul>
 *
 * <p>
 * The interceptor is ordered right after Spring gRPC's authentication interceptor (order {@code -10}), because the
 * token strategy reads the caller that interceptor authenticated: ahead of it the caller is unknown.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GrpcTenantInterceptor
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(name = {
    "io.grpc.ServerInterceptor", "org.springframework.grpc.server.GlobalServerInterceptor",
    "dev.daymor.ultimanexus.jvm.infrastructure.grpc.GrpcTenantInterceptor"
})
public class GrpcTenancyConfig {

    /**
     * Global-interceptor order placing the tenant binding right after Spring gRPC's authentication interceptor,
     * whose order is {@code -10}, so the token strategy reads the authenticated caller.
     */
    static final int TENANT_INTERCEPTOR_ORDER = -9;

    /**
     * Registers the interceptor binding each gRPC call's tenant.
     *
     * @param  tenantContext             the tenant holder each call's tenant is bound into.
     * @param  loggingContext            the logging context the tenant id is bound onto.
     * @param  properties                the bound tenancy configuration.
     * @param  tenantIdentifierResolvers the application's tenant resolver, read under header resolution.
     * @param  callers                   the source of the authenticated caller, read under claim resolution.
     * @return                           the interceptor.
     */
    @Bean
    @GlobalServerInterceptor
    @Order(TENANT_INTERCEPTOR_ORDER)
    @ConditionalOnMissingBean
    public GrpcTenantInterceptor ultimaNexusGrpcTenantInterceptor(
        final TenantContext tenantContext, final LoggingContext loggingContext, final TenancyProperties properties,
        final ObjectProvider<TenantIdentifierResolver> tenantIdentifierResolvers,
        final ObjectProvider<SecurityContextAccessor> callers) {

        final String headerName = properties.headerName();

        if (headerName.toLowerCase(Locale.ROOT).endsWith(Metadata.BINARY_HEADER_SUFFIX)) {

            throw new IllegalStateException("ultima-nexus.tenancy.header-name "
                + headerName
                + " ends in "
                + Metadata.BINARY_HEADER_SUFFIX
                + ", which gRPC reserves for binary metadata, so a gRPC call could "
                + "never carry a tenant in it: choose a header name without that suffix");
        }
        return new GrpcTenantInterceptor(tenantContext, loggingContext,
            resolver(properties, headerName, tenantIdentifierResolvers, callers));
    }

    private static GrpcTenantResolver resolver(
        final TenancyProperties properties, final String headerName,
        final ObjectProvider<TenantIdentifierResolver> tenantIdentifierResolvers,
        final ObjectProvider<SecurityContextAccessor> callers) {

        if (properties.resolver() != Resolver.CLAIM) {

            return GrpcTenantResolver.header(tenantIdentifierResolvers.getObject());
        }
        final SecurityContextAccessor caller = callers.getIfAvailable();

        if (caller == null) {

            throw new IllegalStateException("ultima-nexus.tenancy.resolver=CLAIM reads the tenant of a gRPC call from "
                + "the authenticated caller's token, but no SecurityContextAccessor bean exposes the caller: add the "
                + "framework's security module and the gRPC authentication, or resolve the tenant from a header");
        }
        return GrpcTenantResolver.token(caller, properties.claimName(), headerName);
    }
}
