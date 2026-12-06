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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import java.security.Principal;
import java.util.Locale;
import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;

/**
 * Default {@link RateLimitKeyResolver} covering the four built-in
 * {@code keyBy} strategies — {@code USER}, {@code API_KEY},
 * {@code IP}, and {@code TENANT}.
 *
 * <p>
 * Resolution per strategy:
 * </p>
 * <ul>
 * <li>{@code USER} — the authenticated
 * {@link HttpServletRequest#getUserPrincipal() principal} name;
 * falls back to the client IP for anonymous requests so anonymous
 * traffic is still bounded.</li>
 * <li>{@code API_KEY} — the configured API-key header (default
 * {@code X-API-Key}); falls back to the client IP when the header is
 * absent.</li>
 * <li>{@code IP} — the client IP, decided by {@link ClientAddresses}:
 * the socket remote address, unless that address is a configured
 * trusted proxy, in which case the rightmost {@code X-Forwarded-For}
 * hop that is not itself a trusted proxy. A caller-supplied header
 * is never believed from an untrusted peer, so it cannot be used to
 * present a fresh address on every attempt.</li>
 * <li>{@code TENANT} — the configured tenant header (default
 * {@code X-Tenant-ID}); falls back to the client IP when the header
 * is absent.</li>
 * </ul>
 *
 * <p>
 * An unrecognised strategy name resolves to the client IP, the most
 * conservative bound. The IP fallback guarantees every request maps
 * to <em>some</em> non-blank key, so a missing principal or header
 * never silently disables the limit.
 * </p>
 *
 * {@snippet :
 *
 * final RateLimitKeyResolver resolver
 *     = new DefaultRateLimitKeyResolver("X-API-Key", "X-Tenant-ID", new ClientAddresses(Set.of("10.0.0.1")));
 *
 * final String key = resolver.resolve(request, "IP");
 * }
 *
 * @author Malcolm Rozé
 * @see    RateLimitKeyResolver
 * @since  0.9.0
 */
public final class DefaultRateLimitKeyResolver implements RateLimitKeyResolver {

    /** {@code USER} strategy name. */
    private static final String USER = "USER";

    /** {@code API_KEY} strategy name. */
    private static final String API_KEY = "API_KEY";

    /** {@code TENANT} strategy name. */
    private static final String TENANT = "TENANT";

    /** The header carrying the API key for the {@code API_KEY} strategy. */
    private final String apiKeyHeader;

    /** The header carrying the tenant identifier for the {@code TENANT} strategy. */
    private final String tenantHeader;

    /** Decides the client IP from the peer and the trusted proxies. */
    private final ClientAddresses clientAddresses;

    /**
     * Creates a resolver reading the supplied API-key and tenant
     * header names.
     *
     * @param apiKeyHeader    the header carrying the API key (e.g.
     *                        {@code X-API-Key}).
     * @param tenantHeader    the header carrying the tenant identifier
     *                        (e.g. {@code X-Tenant-ID}).
     * @param clientAddresses decides the client IP from the socket
     *                        peer and the trusted proxies.
     */
    public DefaultRateLimitKeyResolver(
        final String apiKeyHeader, final String tenantHeader, final ClientAddresses clientAddresses) {

        this.apiKeyHeader = Objects.requireNonNull(apiKeyHeader, "apiKeyHeader");
        this.tenantHeader = Objects.requireNonNull(tenantHeader, "tenantHeader");
        this.clientAddresses = Objects.requireNonNull(clientAddresses, "clientAddresses");
    }

    @Override
    public String resolve(final HttpServletRequest request, final String keyBy) {

        return switch (keyBy.strip().toUpperCase(Locale.ROOT)) {

            case USER -> resolveUser(request);
            case API_KEY -> headerOrClientIp(request, apiKeyHeader);
            case TENANT -> headerOrClientIp(request, tenantHeader);
            default -> clientIp(request);
        };
    }

    private String resolveUser(final HttpServletRequest request) {

        final Principal principal = request.getUserPrincipal();

        if (principal != null && !principal.getName().isBlank()) {

            return principal.getName();
        }
        return clientIp(request);
    }

    private String headerOrClientIp(final HttpServletRequest request, final String header) {

        final String value = request.getHeader(header);

        if (value != null && !value.isBlank()) {

            return value.strip();
        }
        return clientIp(request);
    }

    private String clientIp(final HttpServletRequest request) {

        return clientAddresses.resolve(request.getRemoteAddr(), request.getHeader(ClientAddresses.X_FORWARDED_FOR));
    }
}
