/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.springframework.http.ResponseCookie;

/**
 * Builds the cookies of a browser caller.
 *
 * <p>
 * Every cookie is {@code HttpOnly} and {@code SameSite=Strict}, and {@code Secure} unless the deployment is plain
 * HTTP on purpose. The refresh cookie's path is the account routes, so it is attached to a refresh or a sign-out
 * and to no other request; it is not {@code __Host-} prefixed because that prefix demands {@code Path=/} and would
 * widen it to the whole site.
 * </p>
 *
 * {@snippet :
 *
 * List<ResponseCookie> cookies = new AuthCookies(settings).issued(accessToken, 900, refreshToken);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AuthCookies {

    /** The only SameSite value the module issues. */
    private static final String STRICT = "Strict";

    /** The settings. */
    private final AccountWebSettings settings;

    /**
     * Creates the builder.
     *
     * @param settings where the routes are mounted and how the cookies are named.
     */
    public AuthCookies(final AccountWebSettings settings) {

        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * The cookies a browser keeps after a sign-in or a refresh.
     *
     * @param  accessToken      the access token.
     * @param  expiresInSeconds how long the access token lives.
     * @param  refreshToken     the refresh token.
     * @return                  the refresh cookie, and the access cookie when one is configured.
     */
    public
        List<ResponseCookie> issued(final String accessToken, final long expiresInSeconds, final String refreshToken) {

        final List<ResponseCookie> cookies = new ArrayList<>(accessOnly(accessToken, expiresInSeconds));
        cookies.add(
            base(settings.refreshCookieName(), refreshToken, settings.mountPath(), settings.refreshCookieMaxAge()));
        return List.copyOf(cookies);
    }

    /**
     * The cookie a browser keeps after a fresh authentication, which leaves the refresh cookie alone.
     *
     * @param  accessToken      the access token.
     * @param  expiresInSeconds how long it lives.
     * @return                  the access cookie, or nothing when none is configured.
     */
    public List<ResponseCookie> accessOnly(final String accessToken, final long expiresInSeconds) {

        final String name = settings.accessCookieName();

        if (name == null) {

            return List.of();
        }
        return List.of(base(name, accessToken, settings.accessCookiePath(), Duration.ofSeconds(expiresInSeconds)));
    }

    /**
     * The cookies that make a browser forget its session.
     *
     * @return the expired refresh cookie, and the expired access cookie when one is configured.
     */
    public List<ResponseCookie> cleared() {

        final List<ResponseCookie> cookies = new ArrayList<>();
        final String name = settings.accessCookieName();

        if (name != null) {

            cookies.add(base(name, "", settings.accessCookiePath(), Duration.ZERO));
        }
        cookies.add(base(settings.refreshCookieName(), "", settings.mountPath(), Duration.ZERO));
        return List.copyOf(cookies);
    }

    private ResponseCookie base(final String name, final String value, final String path, final Duration maxAge) {

        return ResponseCookie.from(name, value)
            .httpOnly(true)
            .secure(settings.secureCookies())
            .sameSite(STRICT)
            .path(path)
            .maxAge(maxAge)
            .build();
    }
}
