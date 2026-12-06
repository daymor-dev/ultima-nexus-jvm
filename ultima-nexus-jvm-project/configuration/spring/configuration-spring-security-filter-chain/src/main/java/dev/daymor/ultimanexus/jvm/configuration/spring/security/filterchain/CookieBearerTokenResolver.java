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

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

/**
 * Resolves a bearer token from the {@code Authorization} header, falling back
 * to a named cookie on a safe method when the header is absent — the servlet
 * peer of
 * {@link CookieBearerTokenConverter}.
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
 * @see    CookieBearerTokenConverter
 * @see    JwtResourceServerConfig
 * @since  0.9.0
 */
public final class CookieBearerTokenResolver implements BearerTokenResolver {

    /** Header-based resolution, tried before the cookie. */
    private final DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();

    /** Name of the cookie consulted when the header is absent. */
    private final String cookieName;

    /**
     * Creates a resolver falling back to the named cookie.
     *
     * @param cookieName Name of the cookie carrying the bearer token.
     */
    public CookieBearerTokenResolver(final String cookieName) {

        this.cookieName = cookieName;
    }

    /**
     * Resolves the bearer token for the request.
     *
     * @param  request The request to read the credential from.
     * @return         The token, or {@code null} when neither source carries
     *                 one, or only the cookie does on a state-changing
     *                 method.
     */
    @Override
    public @Nullable String resolve(final HttpServletRequest request) {

        final String fromHeader = headerResolver.resolve(request);

        if (fromHeader != null || !CsrfProtection.isSafeMethod(request.getMethod())) {

            return fromHeader;
        }

        return fromCookie(request);
    }

    /**
     * Reads the token from the configured cookie.
     *
     * @param  request The request to read the cookie from.
     * @return         The token, or {@code null} when the cookie is absent or
     *                 blank.
     */
    private @Nullable String fromCookie(final HttpServletRequest request) {

        final Cookie[] cookies = request.getCookies();

        if (cookies == null) {

            return null;
        }

        for (final Cookie cookie: cookies) {

            if (cookieName.equals(cookie.getName()) && !cookie.getValue().isBlank()) {

                return cookie.getValue();
            }
        }

        return null;
    }
}
