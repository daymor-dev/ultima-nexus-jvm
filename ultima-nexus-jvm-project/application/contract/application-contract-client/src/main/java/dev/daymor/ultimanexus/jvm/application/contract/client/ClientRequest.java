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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral outbound request a generated typed client hands to
 * {@link ClientTransport#send}.
 *
 * <p>
 * The immutable carrier names a logical {@code service} (resolved to a base
 * URL by the active transport's configuration, never a hardcoded URL here), a
 * {@code pathTemplate} relative to that base with {@code {name}} placeholders,
 * the {@code pathVariables} bound into those placeholders, the
 * {@code queryParameters} appended to the URL, request {@code headers}, an
 * optional {@code body} to serialize, and the requested response body
 * {@code responseType}. Path variables are substituted and URL-encoded by the
 * active transport, so no encoding or HTTP-library type leaks into the
 * generated client.
 * </p>
 *
 * <p>
 * A query parameter maps a name to an ordered list of values so a repeated
 * parameter (for example {@code ?sort=name&sort=age}, or an {@code IN}-style
 * filter component) is expressed without loss. A single-valued parameter is a
 * one-element list.
 * </p>
 *
 * {@snippet :
 *
 * ClientRequest request = ClientRequest.builder(ClientMethod.GET, "companies", "/{id}")
 *     .pathVariable("id", id)
 *     .header("Accept", "application/json")
 *     .responseType(CompanyResponse.class)
 *     .build();
 *
 * ClientResponse response = transport.send(request);
 * }
 *
 * @param  target          the endpoint the request targets — HTTP method,
 *                         logical service, and path template.
 * @param  pathVariables   the path-variable bindings, keyed by placeholder
 *                         name; never {@code null}, possibly empty,
 *                         iteration-order preserved.
 * @param  queryParameters the query parameters, keyed by name to an ordered
 *                         list of values; never {@code null}, possibly empty,
 *                         iteration-order preserved.
 * @param  headers         the request headers, keyed by header name; never
 *                         {@code null}, possibly empty, iteration-order
 *                         preserved.
 * @param  body            the request body to serialize, or {@code null} when
 *                         the method carries no body.
 * @param  responseType    the type the transport deserializes the response
 *                         body into, or {@code null} when no body is expected.
 * @param  elementType     the element type when {@code responseType} is a
 *                         container ({@code ClientPage} or {@code List}), or
 *                         {@code null} for a scalar response.
 * @author                 Malcolm Rozé
 * @see                    ClientTransport
 * @see                    ClientResponse
 * @since                  0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The map components are defensively copied into unmodifiable views in the canonical constructor, "
        + "so the generated accessors return immutable collections; SpotBugs cannot prove this through the components")
public record ClientRequest(
    Target target, Map<String, String> pathVariables, Map<String, List<String>> queryParameters,
    Map<String, String> headers, @Nullable Object body, @Nullable Class<?> responseType,
    @Nullable Class<?> elementType) {

    /** The {@code target}-component label used in null-checks. */
    private static final String TARGET = "target";

    /**
     * Canonical constructor enforcing non-null required components and
     * defensive, order-preserving copies of the maps.
     *
     * @param target          the targeted endpoint.
     * @param pathVariables   the path-variable bindings.
     * @param queryParameters the query parameters.
     * @param headers         the request headers.
     * @param body            the request body, or {@code null}.
     * @param responseType    the expected response type, or {@code null}.
     * @param elementType     the container element type, or {@code null}.
     */
    public ClientRequest {

        Objects.requireNonNull(target, TARGET);
        Objects.requireNonNull(pathVariables, "pathVariables");
        Objects.requireNonNull(queryParameters, "queryParameters");
        Objects.requireNonNull(headers, "headers");
        pathVariables = Collections.unmodifiableMap(new LinkedHashMap<>(pathVariables));
        queryParameters = copyQueryParameters(queryParameters);
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
    }

    /**
     * Returns the request's HTTP method.
     *
     * @return the method.
     */
    public ClientMethod method() {

        return target.method();
    }

    /**
     * Returns the request's logical service name.
     *
     * @return the service.
     */
    public String service() {

        return target.service();
    }

    /**
     * Returns the request's path template.
     *
     * @return the path template.
     */
    public String pathTemplate() {

        return target.pathTemplate();
    }

    /**
     * Starts a builder for a request against the given method, service, and
     * path template.
     *
     * @param  method       the HTTP method.
     * @param  service      the logical service name.
     * @param  pathTemplate the request path template with {@code {name}}
     *                      placeholders.
     * @return              a new builder.
     */
    public static Builder builder(final ClientMethod method, final String service, final String pathTemplate) {

        return new Builder(new Target(method, service, pathTemplate));
    }

    /**
     * Starts a builder pre-populated with this request's components, so a
     * {@link ClientMiddleware} can produce a rewritten copy (for example
     * adding an {@code Authorization} header) without mutating the original.
     *
     * @return a builder seeded from this request.
     */
    public Builder toBuilder() {

        final Builder builder = new Builder(target).body(body).responseType(responseType).elementType(elementType);
        pathVariables.forEach(builder::pathVariable);
        queryParameters.forEach(builder::queryParameters);
        headers.forEach(builder::header);
        return builder;
    }

    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private static Map<String, List<String>> copyQueryParameters(final Map<String, List<String>> source) {

        final Map<String, List<String>> copy = new LinkedHashMap<>(source.size());

        for (final Map.Entry<String, List<String>> entry: source.entrySet()) {

            copy.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        return Collections.unmodifiableMap(copy);
    }

    /**
     * The endpoint a {@link ClientRequest} targets: its HTTP method, logical
     * service name, and path template. Grouped so the request models the
     * "where" as one unit distinct from its bindings and payload.
     *
     * @param  method       the HTTP method.
     * @param  service      the logical service name, resolved to a base URL by
     *                      the active transport's configuration.
     * @param  pathTemplate the request path relative to the service base URL,
     *                      with {@code {name}} placeholders.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Target(ClientMethod method, String service, String pathTemplate) {

        /**
         * Canonical constructor enforcing non-null components.
         *
         * @param method       the HTTP method.
         * @param service      the logical service name.
         * @param pathTemplate the path template.
         */
        public Target {

            Objects.requireNonNull(method, "method");
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(pathTemplate, "pathTemplate");
        }
    }

    /**
     * Mutable builder for a {@link ClientRequest}. Order-preserving so a
     * generated client emits path variables, query parameters, and headers
     * in a stable, reviewable order.
     *
     * <p>
     * Not thread-safe; a generated client method builds one request on the
     * calling thread and never shares the builder.
     * </p>
     *
     * @author Malcolm Rozé
     * @see    ClientRequest
     * @since  0.9.0
     */
    @SuppressWarnings("PMD.AvoidFieldNameMatchingMethodName")
    public static final class Builder {

        /** The {@code name}-parameter label used in null-checks. */
        private static final String NAME = "name";

        /** The targeted endpoint. */
        private final Target target;

        /** The accumulating path-variable bindings, insertion-ordered. */
        private final Map<String, String> pathVariables = new LinkedHashMap<>();

        /** The accumulating query parameters, insertion-ordered. */
        private final Map<String, List<String>> queryParameters = new LinkedHashMap<>();

        /** The accumulating request headers, insertion-ordered. */
        private final Map<String, String> headers = new LinkedHashMap<>();

        /** The request body to serialize, or {@code null}. */
        private @Nullable Object body;

        /** The expected response type, or {@code null}. */
        private @Nullable Class<?> responseType;

        /** The container element type, or {@code null}. */
        private @Nullable Class<?> elementType;

        private Builder(final Target target) {

            this.target = Objects.requireNonNull(target, TARGET);
        }

        /**
         * Binds a value into a {@code {name}} placeholder of the path
         * template. A {@code null} value is skipped, so an optional path
         * segment simply stays unbound.
         *
         * @param  name  the placeholder name.
         * @param  value the value to bind, or {@code null} to skip.
         * @return       this builder.
         */
        public Builder pathVariable(final String name, final @Nullable Object value) {

            if (value != null) {

                pathVariables.put(Objects.requireNonNull(name, NAME), value.toString());
            }
            return this;
        }

        /**
         * Appends a single-valued query parameter. A {@code null} value is
         * skipped, so an absent optional filter component adds nothing to
         * the URL.
         *
         * @param  name  the parameter name.
         * @param  value the value, or {@code null} to skip.
         * @return       this builder.
         */
        public Builder queryParameter(final String name, final @Nullable Object value) {

            if (value != null) {

                queryParameters.computeIfAbsent(Objects.requireNonNull(name, NAME), key -> new ArrayList<>())
                    .add(value.toString());
            }
            return this;
        }

        /**
         * Appends every value of a multi-valued query parameter, preserving
         * order. A {@code null} list is skipped; {@code null} elements
         * within the list are skipped.
         *
         * @param  name   the parameter name.
         * @param  values the values, or {@code null} to skip.
         * @return        this builder.
         */
        public Builder queryParameters(final String name, final @Nullable List<?> values) {

            if (values != null) {

                for (final Object value: values) {

                    queryParameter(name, value);
                }
            }
            return this;
        }

        /**
         * Adds a request header. A {@code null} value is skipped.
         *
         * @param  name  the header name.
         * @param  value the header value, or {@code null} to skip.
         * @return       this builder.
         */
        public Builder header(final String name, final @Nullable String value) {

            if (value != null) {

                headers.put(Objects.requireNonNull(name, NAME), value);
            }
            return this;
        }

        /**
         * Sets the request body to serialize.
         *
         * @param  requestBody the body, or {@code null} for a bodyless
         *                     method.
         * @return             this builder.
         */
        public Builder body(final @Nullable Object requestBody) {

            this.body = requestBody;
            return this;
        }

        /**
         * Sets the type the transport deserializes the response body into.
         *
         * @param  type the expected response type, or {@code null} when no
         *              body is expected.
         * @return      this builder.
         */
        public Builder responseType(final @Nullable Class<?> type) {

            this.responseType = type;
            return this;
        }

        /**
         * Sets the element type when the response is a container
         * ({@code ClientPage} or {@code List}).
         *
         * @param  type the container element type, or {@code null} for a
         *              scalar response.
         * @return      this builder.
         */
        public Builder elementType(final @Nullable Class<?> type) {

            this.elementType = type;
            return this;
        }

        /**
         * Builds the immutable request.
         *
         * @return the request.
         */
        public ClientRequest build() {

            return new ClientRequest(target, pathVariables, queryParameters, headers, body, responseType, elementType);
        }
    }
}
