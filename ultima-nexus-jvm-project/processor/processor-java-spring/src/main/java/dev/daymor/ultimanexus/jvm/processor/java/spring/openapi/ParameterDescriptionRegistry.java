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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.Map;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Static framework-owned description text for the path, header,
 * and query parameters the framework emits on every generated
 * controller handler.
 *
 * <p>
 * Every parameter name in this registry corresponds to a framework
 * convention, not a user-supplied identifier — {@code id} is always
 * the resource identifier path variable, {@code ifMatch} is always
 * the {@code If-Match} header per RFC 7232, and so on. The
 * descriptions therefore live with the framework, not in user
 * Javadoc.
 * </p>
 *
 * <p>
 * The registry is a closed enumeration of names recognised by the
 * generator. Names absent from the registry (the typed
 * {@code FilterRequest} / {@code AggregateRequest} / typed body
 * parameters) draw their descriptions from the user's source-type
 * Javadoc via {@link SchemaAnnotationEmitter}.
 * </p>
 *
 * {@snippet :
 *
 * Optional<String> description = ParameterDescriptionRegistry.lookup("ifMatch");
 *
 * description.ifPresent(text -> parameterAnnotationBuilder.addMember("description", "$S", text));
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerOpenApiWeave
 * @since  0.9.0
 */
@Internal
public final class ParameterDescriptionRegistry {

    /** Lookup table from framework-conventional parameter name to user-facing description. */
    private static final Map<String, String> DESCRIPTIONS = Map.ofEntries(
        Map.entry("id", "Identifier of the target resource."), Map.entry("body", "Request body payload."),
        Map.entry("query",
            "Pagination, sort, and projection parameters (page, size, sort, fields) carried as a typed query bundle."),
        Map.entry("filter", "Typed filter parameters flattened onto the query string for predicate-driven retrieval."),
        Map.entry("aggregate",
            "Typed aggregation request flattened onto the query string for grouped scalar projections."),
        Map.entry("ifMatch",
            "RFC 7232 If-Match precondition header. Send the cached ETag value to make this write conditional on the"
                + " resource being unchanged since it was last fetched."),
        Map.entry("ifNoneMatch",
            "RFC 7232 If-None-Match precondition header. Send the cached ETag value to fast-path a 304 Not Modified"
                + " response when the resource has not changed."),
        Map.entry("ifModifiedSince",
            "RFC 7232 If-Modified-Since precondition header. Send the cached Last-Modified timestamp to fast-path a"
                + " 304 Not Modified response when the resource has not changed."),
        Map.entry("ifUnmodifiedSince",
            "RFC 7232 If-Unmodified-Since precondition header. Send the cached Last-Modified timestamp to make this"
                + " write conditional on the resource being unchanged since that time."),
        Map.entry("contentType",
            "Optional Content-Type override. When set to application/json-patch+json or"
                + " application/merge-patch+json the server applies the corresponding RFC 6902 or RFC 7396 strategy"
                + " instead of the default merge-DTO strategy."));

    private ParameterDescriptionRegistry() {

        // Not instantiable
    }

    /**
     * Returns the framework-owned description for a generated
     * controller parameter, or an empty {@link Optional} when the
     * name is not recognised (typically a user-supplied body /
     * filter / aggregate parameter).
     *
     * @param  parameterName the simple parameter name as emitted
     *                       by the generator (e.g. {@code id},
     *                       {@code ifMatch})
     * @return               the description text wrapped in
     *                       {@link Optional}, empty when the name
     *                       is not registered
     */
    public static Optional<String> lookup(final String parameterName) {

        return Optional.ofNullable(DESCRIPTIONS.get(parameterName));
    }
}
