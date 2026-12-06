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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import java.net.HttpCookie;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The cookies a browser client keeps: stored from {@code Set-Cookie}, sent back only to the paths they are scoped to,
 * and forgotten when they expire.
 *
 * {@snippet :
 *
 * jar.remember(answer);
 * String header = jar.headerFor("/api/auth/refresh");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CookieJar {

    /** The cookies by name. */
    private final Map<String, HttpCookie> cookies = new LinkedHashMap<>();

    @Nullable
    HttpCookie get(final String name) {

        return cookies.get(name);
    }

    void remember(final AccountAnswer answer) {

        for (final String header: answer.cookieHeaders()) {

            for (final HttpCookie cookie: HttpCookie.parse(header)) {

                if (cookie.getMaxAge() == 0) {

                    cookies.remove(cookie.getName());
                } else {

                    cookies.put(cookie.getName(), cookie);
                }
            }
        }
    }

    String headerFor(final String path) {

        final StringBuilder header = new StringBuilder();

        for (final HttpCookie cookie: cookies.values()) {

            if (path.startsWith(cookie.getPath())) {

                if (!header.isEmpty()) {

                    header.append("; ");
                }
                header.append(cookie.getName()).append('=').append(cookie.getValue());
            }
        }
        return header.toString();
    }
}
