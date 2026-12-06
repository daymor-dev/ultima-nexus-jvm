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

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral view over the inbound carrier from which a
 * {@link TenantIdentifierResolver} reads the tenant identifier.
 *
 * <p>
 * Keeping the resolver's input behind this narrow abstraction lets the
 * application layer define tenant-resolution strategies (by header, by
 * host name) without importing the servlet API. The infrastructure layer
 * adapts the concrete carrier (an {@code HttpServletRequest}, a reactive
 * exchange) onto it.
 * </p>
 *
 * <p>
 * The source is read before the request is authenticated, so it offers
 * what the request carries and nothing about who sent it. A tenant taken
 * from the caller's token is resolved after authentication instead (see
 * {@link TokenTenant}).
 * </p>
 *
 * {@snippet :
 *
 * TenantIdentifierResolver byHeader = source -> Optional.ofNullable(source.header("X-Tenant-Id"));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantIdentifierResolver
 * @since  0.9.0
 */
@FunctionalInterface
public interface TenantResolutionSource {

    /**
     * Returns the value of the named request header, or {@code null}
     * when the header is absent.
     *
     * @param  name The header name (case-insensitive per HTTP).
     * @return      the header value, or {@code null} when absent.
     */
    @Nullable
    String header(String name);
}
