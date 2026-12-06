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

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import com.jayway.jsonpath.JsonPath;
import com.jayway.jsonpath.PathNotFoundException;
import org.jspecify.annotations.Nullable;

/**
 * What an account route answered: the status, the headers and the body.
 *
 * {@snippet :
 *
 * String token = answer.text("$.accessToken");
 * }
 *
 * @param  status  the HTTP status.
 * @param  headers the response headers by name, ignoring case.
 * @param  body    the body, empty when there was none.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record AccountAnswer(int status, Map<String, List<String>> headers, String body) {

    /** The header that carries the cookies the application sets. */
    private static final String SET_COOKIE = "Set-Cookie";

    /**
     * Canonical constructor copying the headers.
     *
     * @param status  the HTTP status.
     * @param headers the response headers.
     * @param body    the body.
     */
    public AccountAnswer {

        final Map<String, List<String>> copy = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.forEach((name, values) -> copy.put(name, List.copyOf(values)));
        headers = Collections.unmodifiableMap(copy);
    }

    /**
     * Reads a string out of the JSON body.
     *
     * @param  path a JSON path such as {@code $.accessToken}.
     * @return      the string.
     */
    public String text(final String path) {

        return JsonPath.read(body, path);
    }

    /**
     * Whether the JSON body has a value at a path.
     *
     * @param  path a JSON path.
     * @return      {@code true} when there is one.
     */
    public boolean has(final String path) {

        try {

            JsonPath.read(body, path);
            return true;
        } catch (final PathNotFoundException absent) {

            return false;
        }
    }

    /**
     * The first value of a header.
     *
     * @param  name the header's name.
     * @return      the value, or {@code null} when the answer has none.
     */
    public @Nullable String header(final String name) {

        final List<String> values = headers.get(name);

        if (values == null || values.isEmpty()) {

            return null;
        }
        return values.getFirst();
    }

    /**
     * The {@code Set-Cookie} headers.
     *
     * @return the headers, empty when none was sent.
     */
    public List<String> cookieHeaders() {

        return headers.getOrDefault(SET_COOKIE, List.of());
    }

    /**
     * The {@code Set-Cookie} header of a cookie.
     *
     * @param  name the cookie's name.
     * @return      the header, or an empty string when the cookie was not set.
     */
    public String cookieHeader(final String name) {

        return cookieHeaders().stream().filter(cookie -> cookie.startsWith(name + "=")).findFirst().orElse("");
    }

    /**
     * The part of the answer that must not differ between two causes that look alike from outside: the status, the
     * challenge, the content type and the body.
     *
     * @return the comparable part.
     */
    public String observable() {

        return status + "|" + header("WWW-Authenticate") + "|" + header("Content-Type") + "|" + body;
    }
}
