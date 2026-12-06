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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpCookie;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthenticationToken;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Resolves a bearer token from the {@code Authorization} header, falling back
 * to a named cookie on a safe method when the header is absent.
 *
 * <p>
 * A browser media element and a plain download navigation issue their own
 * requests and offer no place to put a header, so an endpoint secured by a
 * bearer token alone is unreachable from them however correct the client is.
 * A cookie is the one credential the browser attaches to those requests
 * unprompted.
 * </p>
 *
 * <p>
 * The header is tried first and the cookie is only a fallback, so a client
 * that can send a header is never affected by the presence of a cookie. A
 * credential in a query parameter is deliberately not offered as a third
 * source: it is recorded in browser history and in access logs at every hop,
 * which no transport encryption prevents and no short lifetime excuses.
 * </p>
 *
 * <p>
 * The cookie is read on safe methods only — {@code GET}, {@code HEAD},
 * {@code OPTIONS}, {@code TRACE}. The requests it exists for are navigations
 * and media fetches, all of them safe, while any state-changing request can
 * send the header; and a credential the browser attaches unprompted must never
 * authenticate a change, since that is exactly what a forged request would
 * ride on. It also keeps such a request out of the anti-forgery exemption
 * that a header-authenticated one enjoys.
 * </p>
 *
 * <p>
 * Soundness depends on how the cookie is issued and on the deployment, not on
 * this class: the cookie must be {@code HttpOnly} so scripting cannot read it,
 * {@code Secure} so it never crosses a plaintext hop, and
 * {@code SameSite=Strict} so the browser withholds it from cross-site
 * requests — defence in depth on top of the safe-method rule, not a
 * replacement for it. It is meaningful only where one origin serves both the
 * bundle and the API.
 * </p>
 *
 * {@snippet :
 * # application.properties
 * ultima-nexus.security.filter-chain.jwt.bearer-token-cookie = access_token
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveJwtResourceServerConfig
 * @since  0.9.0
 */
public final class CookieBearerTokenConverter implements ServerAuthenticationConverter {

    /** Header-based resolution, tried before the cookie. */
    private final ServerBearerTokenAuthenticationConverter headerConverter
        = new ServerBearerTokenAuthenticationConverter();

    /** Name of the cookie consulted when the header is absent. */
    private final String cookieName;

    /**
     * Creates a converter falling back to the named cookie.
     *
     * @param cookieName Name of the cookie carrying the bearer token.
     */
    public CookieBearerTokenConverter(final String cookieName) {

        this.cookieName = cookieName;
    }

    /**
     * Resolves the bearer token for the exchange.
     *
     * @param  exchange The exchange to read the credential from.
     * @return          The bearer-token authentication, or an empty
     *                  {@link Mono} when neither source carries one.
     */
    @Override
    public Mono<Authentication> convert(final ServerWebExchange exchange) {

        return headerConverter.convert(exchange).switchIfEmpty(Mono.fromSupplier(() -> fromCookie(exchange)));
    }

    /**
     * Reads the token from the configured cookie.
     *
     * @param  exchange The exchange to read the cookie from.
     * @return          The bearer-token authentication, or {@code null} when
     *                  the cookie is absent or blank, or the method changes
     *                  state.
     */
    private @Nullable AbstractAuthenticationToken fromCookie(final ServerWebExchange exchange) {

        if (!CsrfProtection.isSafeMethod(exchange.getRequest().getMethod().name())) {

            return null;
        }
        final HttpCookie cookie = exchange.getRequest().getCookies().getFirst(cookieName);

        if (cookie == null || cookie.getValue().isBlank()) {

            return null;
        }

        return new BearerTokenAuthenticationToken(cookie.getValue());
    }
}
