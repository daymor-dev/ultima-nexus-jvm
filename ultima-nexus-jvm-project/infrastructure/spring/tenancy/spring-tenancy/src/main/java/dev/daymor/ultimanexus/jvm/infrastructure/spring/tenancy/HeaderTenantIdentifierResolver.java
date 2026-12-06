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

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource;

/**
 * Resolves the tenant identifier from a configured request header.
 *
 * <p>
 * The default header name is {@code X-Tenant-Id}, overridable through
 * {@code ultima-nexus.tenancy.header-name}. A blank header value is
 * treated as absent, so a present-but-empty header does not bind a
 * blank tenant.
 * </p>
 *
 * {@snippet :
 *
 * TenantIdentifierResolver resolver = new HeaderTenantIdentifierResolver("X-Tenant-Id");
 *
 * Optional<String> tenant = resolver.resolve(source);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantIdentifierResolver
 * @since  0.9.0
 */
public final class HeaderTenantIdentifierResolver implements TenantIdentifierResolver {

    /** The request header carrying the tenant identifier. */
    private final String headerName;

    /**
     * Creates a resolver reading the tenant from {@code headerName}.
     *
     * @param headerName the request header carrying the tenant
     *                   identifier.
     */
    public HeaderTenantIdentifierResolver(final String headerName) {

        this.headerName = Objects.requireNonNull(headerName, "headerName");
    }

    @Override
    public Optional<String> resolve(final TenantResolutionSource source) {

        return Optional.ofNullable(source.header(headerName)).filter(value -> !value.isBlank());
    }
}
