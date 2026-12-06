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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.net.URI;
import java.util.Objects;

import org.springframework.web.util.UriComponentsBuilder;

/**
 * Builds the {@code Location} a static-factory action answers with.
 *
 * <p>
 * The blocking stack names the created row under the controller's own route as the request reached it. A reactive
 * controller sees its route without any prefix the server adds in front (an {@code /api} base path, for example),
 * so the location is derived from the request itself: the request URI minus the action's segment, plus the
 * identifier of the created row.
 * </p>
 *
 * {@snippet :
 *
 * URI location = ActionLocation.of(URI.create("http://host/api/playlists/starter"), "starter", 7);
 * // http://host/api/playlists/7
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ActionLocation {

    private ActionLocation() {

        // Not instantiable
    }

    /**
     * Returns the location of the row a static-factory action created.
     *
     * @param  requestUri               the URI the action was requested on.
     * @param  actionSegment            the action's path segment, the last segment of the request path.
     * @param  id                       the identifier of the created row.
     * @return                          the request URI with the action segment replaced by the identifier, query
     *                                  dropped.
     * @throws IllegalArgumentException when the request path does not end with the action segment.
     */
    public static URI of(final URI requestUri, final String actionSegment, final Object id) {

        Objects.requireNonNull(requestUri, "requestUri");
        Objects.requireNonNull(actionSegment, "actionSegment");
        Objects.requireNonNull(id, "id");
        final String path = withoutTrailingSlash(requestUri.getRawPath());
        final String suffix = "/" + actionSegment;

        if (!path.endsWith(suffix)) {

            throw new IllegalArgumentException(
                "The request path '" + path + "' does not end with the action segment '" + actionSegment + "'.");
        }
        return UriComponentsBuilder.fromUri(requestUri)
            .replaceQuery(null)
            .replacePath(path.substring(0, path.length() - suffix.length()))
            .pathSegment(String.valueOf(id))
            .build()
            .toUri();
    }

    private static String withoutTrailingSlash(final String path) {

        if (path.length() > 1 && path.endsWith("/")) {

            return path.substring(0, path.length() - 1);
        }
        return path;
    }
}
