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
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Where the account routes are mounted and how their cookies are issued.
 *
 * <p>
 * The refresh cookie is scoped to the account routes and to nothing else, so the browser attaches it to a refresh
 * or a sign-out and to no other request. The access cookie, when a name is configured, is scoped to the API prefix
 * so media elements can fetch with it; the chain reads it on safe methods only.
 * </p>
 *
 * {@snippet :
 *
 * AccountWebSettings settings
 *     = new AccountWebSettings("/api/auth", "__Secure-refresh_token", null, "/api", true, Duration.ofDays(30));
 * }
 *
 * @param  mountPath           the absolute path the account routes are served under, API prefix included.
 * @param  refreshCookieName   the name of the refresh cookie.
 * @param  accessCookieName    the name of the access cookie, or {@code null} to issue none.
 * @param  accessCookiePath    the path the access cookie is scoped to.
 * @param  secureCookies       whether the cookies carry the {@code Secure} attribute.
 * @param  refreshCookieMaxAge how long the browser keeps the refresh cookie.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record AccountWebSettings(
    String mountPath, String refreshCookieName, @Nullable String accessCookieName, String accessCookiePath,
    boolean secureCookies, Duration refreshCookieMaxAge) {

    /** The prefix that makes a browser refuse the cookie unless it was set over a secure connection. */
    private static final String SECURE_PREFIX = "__Secure-";

    /**
     * Canonical constructor refusing settings whose cookies a browser would reject or that would widen the refresh
     * cookie.
     *
     * @param mountPath           the absolute path of the routes.
     * @param refreshCookieName   the refresh cookie's name.
     * @param accessCookieName    the access cookie's name, or {@code null} for none.
     * @param accessCookiePath    the access cookie's path.
     * @param secureCookies       whether the cookies are {@code Secure}.
     * @param refreshCookieMaxAge how long the refresh cookie lives.
     */
    public AccountWebSettings {

        Objects.requireNonNull(mountPath, "mountPath");
        Objects.requireNonNull(refreshCookieName, "refreshCookieName");
        Objects.requireNonNull(accessCookiePath, "accessCookiePath");
        Objects.requireNonNull(refreshCookieMaxAge, "refreshCookieMaxAge");

        if (!mountPath.startsWith("/") || mountPath.length() > 1 && mountPath.endsWith("/")) {

            throw new IllegalArgumentException(
                "The account routes' mount path must start with a slash and not end with one: " + mountPath);
        }

        if (refreshCookieName.isBlank()) {

            throw new IllegalArgumentException("The refresh cookie needs a name.");
        }

        if (!secureCookies
            && (refreshCookieName.startsWith(SECURE_PREFIX)
                || accessCookieName != null && accessCookieName.startsWith(SECURE_PREFIX))) {

            throw new IllegalArgumentException(
                "A cookie named with the " + SECURE_PREFIX + " prefix must be Secure: a browser refuses it otherwise.");
        }

        if (refreshCookieMaxAge.isNegative() || refreshCookieMaxAge.isZero()) {

            throw new IllegalArgumentException("The refresh cookie must live longer than zero.");
        }
    }
}
