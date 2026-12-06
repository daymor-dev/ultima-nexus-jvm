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

package dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

import com.nimbusds.jose.util.JSONObjectUtils;
import com.sun.net.httpserver.HttpExchange;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * The HTTP plumbing the stub provider's endpoints share: reading form and
 * query parameters, and answering with JSON or a redirect.
 *
 * {@snippet :
 *
 * Map<String, String> query = StubHttp.parameters(exchange.getRequestURI().getRawQuery());
 * StubHttp.redirect(exchange, StubHttp.withParameters(query.get("redirect_uri"), Map.of("code", code)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubHttp {

    /** Separates one parameter from the next. */
    private static final char PAIR_SEPARATOR = '&';

    /** Separates a parameter's name from its value. */
    private static final char VALUE_SEPARATOR = '=';

    /** Starts a query. */
    private static final char QUERY_START = '?';

    /** Tells the server no body follows. */
    private static final int NO_BODY = -1;

    private StubHttp() {

        // Not instantiable
    }

    /**
     * Decodes {@code application/x-www-form-urlencoded} parameters — a query
     * or a form body.
     *
     * @param  encoded The encoded parameters, or {@code null} when absent.
     * @return         The parameters in the order sent; the first value wins
     *                 for a repeated name.
     */
    static Map<String, String> parameters(final @Nullable String encoded) {

        if (encoded == null || encoded.isEmpty()) {

            return Map.of();
        }
        final Map<String, String> decoded = new LinkedHashMap<>();

        for (final String pair: encoded.split(String.valueOf(PAIR_SEPARATOR))) {

            final int split = pair.indexOf(VALUE_SEPARATOR);

            if (split < 0) {

                decoded.putIfAbsent(decode(pair), "");
            } else {

                decoded.putIfAbsent(decode(pair.substring(0, split)), decode(pair.substring(split + 1)));
            }
        }

        return Collections.unmodifiableMap(decoded);
    }

    /**
     * Appends parameters to a URL's query.
     *
     * @param  base       The URL, with or without a query already.
     * @param  parameters The parameters to append, in order.
     * @return            The URL carrying the parameters.
     */
    static String withParameters(final String base, final Map<String, String> parameters) {

        if (base.indexOf(QUERY_START) < 0) {

            return base + QUERY_START + encoded(parameters);
        }

        return base + PAIR_SEPARATOR + encoded(parameters);
    }

    /**
     * Encodes parameters as {@code application/x-www-form-urlencoded}.
     *
     * @param  parameters The parameters, in order.
     * @return            The encoded form.
     */
    static String encoded(final Map<String, String> parameters) {

        final StringJoiner form = new StringJoiner(String.valueOf(PAIR_SEPARATOR));

        for (final Map.Entry<String, String> parameter: parameters.entrySet()) {

            form.add(encode(parameter.getKey()) + VALUE_SEPARATOR + encode(parameter.getValue()));
        }

        return form.toString();
    }

    /**
     * Reads the request body as text.
     *
     * @param  exchange    The exchange.
     * @return             The body, empty when none was sent.
     * @throws IOException When the body cannot be read.
     */
    static String body(final HttpExchange exchange) throws IOException {

        return new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Answers with a JSON object.
     *
     * @param  exchange    The exchange.
     * @param  status      The status to answer with.
     * @param  payload     The object to serialise.
     * @throws IOException When the response cannot be written.
     */
    static void json(final HttpExchange exchange, final HttpStatus status, final Map<String, ?> payload)
        throws IOException {

        final byte[] bytes = JSONObjectUtils.toJSONString(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getRequestBody().readAllBytes();
        exchange.getResponseHeaders().add(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE);
        exchange.getResponseHeaders().add(HttpHeaders.CACHE_CONTROL, "no-store");
        exchange.sendResponseHeaders(status.value(), bytes.length);

        try (OutputStream out = exchange.getResponseBody()) {

            out.write(bytes);
        }
    }

    /**
     * Answers with a redirect, the way a provider sends a browser back.
     *
     * @param  exchange    The exchange.
     * @param  location    Where the browser is sent.
     * @throws IOException When the response cannot be written.
     */
    static void redirect(final HttpExchange exchange, final String location) throws IOException {

        exchange.getRequestBody().readAllBytes();
        exchange.getResponseHeaders().add(HttpHeaders.LOCATION, location);
        exchange.sendResponseHeaders(HttpStatus.FOUND.value(), NO_BODY);
        exchange.close();
    }

    private static String decode(final String value) {

        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String encode(final String value) {

        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
