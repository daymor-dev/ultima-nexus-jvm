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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import java.util.List;

import org.springframework.context.ApplicationContext;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.csrf.CsrfWebFilter;

/**
 * Reports whether the reactive security chain serving a path protects it
 * against cross-site request forgery.
 *
 * <p>
 * The reactive peer of {@link ServletCsrfProbe}: the chains are consulted in
 * their declared order, as the server consults them, and the first one that
 * matches a write to the path is the one whose filters decide. The protection
 * is exactly the presence of a {@link CsrfWebFilter} among them.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public boolean isCsrfEnforced() {
 *
 *     return ReactiveCsrfProbe.enforcedOn(applicationContext, getBasePath());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ServletCsrfProbe
 * @since  0.9.0
 */
public final class ReactiveCsrfProbe {

    private ReactiveCsrfProbe() {

        // Not instantiable
    }

    /**
     * Returns whether the chain that handles a write to the path demands the
     * anti-forgery token.
     *
     * @param  context the running application's context
     * @param  path    the request path, API prefix included
     * @return         {@code true} when the handling chain carries a
     *                 {@link CsrfWebFilter}; {@code false} when it does not,
     *                 or when no chain handles the path
     */
    public static boolean enforcedOn(final ApplicationContext context, final String path) {

        final MockServerWebExchange write = MockServerWebExchange.from(MockServerHttpRequest.post(path));
        final List<SecurityWebFilterChain> chains
            = context.getBeanProvider(SecurityWebFilterChain.class).orderedStream().toList();

        for (final SecurityWebFilterChain chain: chains) {

            if (Boolean.TRUE.equals(chain.matches(write).block())) {

                return Boolean.TRUE.equals(chain.getWebFilters().any(CsrfWebFilter.class::isInstance).block());
            }
        }
        return false;
    }
}
