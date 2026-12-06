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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Stream;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;

/**
 * Reads a person's appearance choice from a cookie on the current request.
 *
 * <p>
 * A cookie rather than browser storage, because the server has to know the choice
 * BEFORE it renders the first byte. Browser storage cannot be read server-side at
 * all, which forces the page to render one appearance and then correct itself — the
 * flash of the wrong theme that hand-rolled switchers are known for, and which no
 * amount of client-side care removes. A cookie arrives with the request, so the
 * document is right the first time and no pre-paint script is needed.
 * </p>
 *
 * <p>
 * Not {@code HttpOnly}: the switch changes the appearance without a round trip, so
 * the page's own script writes it too. That is sound here and would not be for a
 * credential — a script that reads which theme somebody likes learns nothing worth
 * having. It is {@code SameSite=Lax} and, on a secure request, {@code Secure}.
 * </p>
 *
 * {@snippet :
 *
 * final UiAppearance appearance = new CookieAppearanceSource(request).currentAppearance();
 * }
 *
 * @author Malcolm Rozé
 * @see    dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearanceSource
 * @since  0.9.0
 */
public final class CookieAppearanceSource {

    /** The cookie a choice is carried in. */
    public static final String COOKIE_NAME = "un-appearance";

    /** How long a choice outlives the session that made it. */
    private static final Duration COOKIE_MAX_AGE = Duration.ofDays(365);

    private CookieAppearanceSource() {

        // Not instantiable
    }

    /**
     * Writes a choice to the response as a cookie.
     *
     * <p>
     * The PREFERENCE is stored and never the resolution: writing back the
     * light-or-dark a {@link UiAppearance#SYSTEM} choice happened to resolve to would
     * silently freeze it, so the device's own evening switch would stop working and
     * nothing would report an error.
     * </p>
     *
     * @param request    the request the choice was made on, read for whether it was
     *                   secure so the cookie is too
     * @param response   the response to set the cookie on
     * @param appearance the choice to remember
     */
    public static void store(
        final HttpServletRequest request, final HttpServletResponse response, final UiAppearance appearance) {

        final Cookie cookie = new Cookie(COOKIE_NAME, appearance.token());
        cookie.setPath("/");
        cookie.setMaxAge((int) COOKIE_MAX_AGE.toSeconds());
        cookie.setHttpOnly(false);
        cookie.setSecure(request.isSecure());
        cookie.setAttribute("SameSite", "Lax");
        response.addCookie(cookie);
    }

    /**
     * The appearance the given request's cookie names.
     *
     * <p>
     * Static rather than an instance implementing the appearance-source seam, because the
     * answer belongs to ONE request: an instance outliving it would answer from a request that
     * has already been recycled. A caller that needs the seam binds this to the current request
     * itself, which is a one-line lambda and is honest about the scope.
     * </p>
     *
     * <p>
     * A null request and a null cookie array are both real: a browser that has never stored the
     * preference sends no cookies at all. Both mean "no choice", which is
     * {@link UiAppearance#SYSTEM}.
     * </p>
     *
     * @param  request the request whose cookies carry the choice
     * @return         the choice, or {@link UiAppearance#SYSTEM}
     */
    public static UiAppearance readFrom(final HttpServletRequest request) {

        return Stream.ofNullable(request)
            .map(HttpServletRequest::getCookies)
            .filter(Objects::nonNull)
            .flatMap(Arrays::stream)
            .filter(cookie -> COOKIE_NAME.equals(cookie.getName()))
            .findFirst()
            .map(cookie -> UiAppearance.of(cookie.getValue()))
            .orElse(UiAppearance.SYSTEM);
    }
}
