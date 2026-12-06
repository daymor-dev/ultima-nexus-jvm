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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import java.net.InetAddress;
import java.net.InetSocketAddress;

import org.jspecify.annotations.Nullable;
import org.springframework.http.server.reactive.ServerHttpRequest;

/**
 * Reads the socket peer's address from a reactive request.
 *
 * <p>
 * The reactive counterpart of {@code HttpServletRequest#getRemoteAddr()}: the
 * servlet API hands over a string, WebFlux a socket address that may be
 * missing or unresolved. Kept in one place so the key resolver and the route
 * filter feed the trusted-proxy rule the same value.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    DefaultReactiveRateLimitKeyResolver
 * @see    ReactiveRouteRateLimitWebFilter
 * @since  0.9.0
 */
final class PeerAddresses {

    private PeerAddresses() {

        // Not instantiable
    }

    /**
     * The socket peer's address, as the server reports it.
     *
     * @param  request The request.
     * @return         The address, or {@code null} when the server does not know
     *                 it.
     */
    static @Nullable String of(final ServerHttpRequest request) {

        final InetSocketAddress remote = request.getRemoteAddress();

        if (remote == null) {

            return null;
        }
        final InetAddress address = remote.getAddress();

        if (address == null) {

            return remote.getHostString();
        }
        return address.getHostAddress();
    }
}
