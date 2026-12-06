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

package dev.daymor.ultimanexus.jvm.infrastructure.client.jdk;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;

/**
 * Builds the URI a typed-client request is sent to: the service base URL, the
 * path template with its variables URL-encoded, and the query string.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdkRequestUris {

    private JdkRequestUris() {

        // Not instantiable
    }

    /**
     * Returns the URI the given request is sent to at the given endpoint.
     *
     * @param  endpoint the service endpoint whose base URL leads.
     * @param  request  the request whose path and query follow.
     * @return          the request URI.
     */
    static URI uriFor(final JdkServiceEndpoint endpoint, final ClientRequest request) {

        return URI.create(endpoint.baseUrl() + expandPath(request) + queryString(request));
    }

    private static String expandPath(final ClientRequest request) {

        String path = request.pathTemplate();

        for (final Map.Entry<String, String> variable: request.pathVariables().entrySet()) {

            path = path.replace("{" + variable.getKey() + "}", encode(variable.getValue()));
        }
        return path;
    }

    private static String queryString(final ClientRequest request) {

        if (request.queryParameters().isEmpty()) {

            return "";
        }
        final StringJoiner joiner = new StringJoiner("&", "?", "");

        for (final Map.Entry<String, List<String>> parameter: request.queryParameters().entrySet()) {

            final String name = encode(parameter.getKey());

            for (final String value: parameter.getValue()) {

                joiner.add(name + "=" + encode(value));
            }
        }
        return joiner.toString();
    }

    private static String encode(final String value) {

        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
