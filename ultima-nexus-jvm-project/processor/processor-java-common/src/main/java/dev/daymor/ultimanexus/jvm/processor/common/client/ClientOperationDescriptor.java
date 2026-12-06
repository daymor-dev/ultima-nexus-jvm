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

package dev.daymor.ultimanexus.jvm.processor.common.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * A backend-neutral description of one endpoint a generated typed client
 * calls.
 *
 * <p>
 * This is the single, unified endpoint model the framework does not otherwise
 * have: the server-side shape is derived imperatively across many controller
 * generators (base CRUD, bulk, actions, transitions, relationships,
 * projections), each picking a hardcoded HTTP mapping. A client emitter reads a
 * flat list of these descriptors instead — one per method it should generate —
 * so it never re-walks that decision tree. The descriptor names the client
 * {@code methodName}, the HTTP {@code method}, the {@code pathTemplate} relative
 * to the service base with {@code {name}} placeholders, the ordered
 * {@code pathParameters} and {@code queryParameters} the method binds, the
 * {@code requestBodyType} to send (or {@code null} for a bodyless call), and the
 * {@code responseType} to decode (or {@code null} when no body is expected).
 * </p>
 *
 * <p>
 * The model carries no language- or framework-specific type: it is expressed in
 * JavaPoet {@link TypeName}s and plain strings, so a Java emitter renders it
 * today and a future emitter for another target language reads the same
 * descriptors.
 * </p>
 *
 * {@snippet :
 *
 * ClientOperationDescriptor delete = new ClientOperationDescriptor("deleteById", "DELETE", "/{id}",
 *     List.of(new ClientParameter("id", idType, "id")), List.of(), null, null, null, ClientOperationKind.EXCHANGE,
 *     ClientPathBase.ENTITY);
 * }
 *
 * @param  methodName      the generated client method name.
 * @param  method          the HTTP method, one of {@code GET}, {@code HEAD},
 *                         {@code POST}, {@code PUT}, {@code PATCH},
 *                         {@code DELETE}.
 * @param  pathTemplate    the path relative to the service base, with
 *                         {@code {name}} placeholders.
 * @param  pathParameters  the path parameters bound into the template, in
 *                         declaration order.
 * @param  queryParameters the query parameters the method appends, in
 *                         declaration order.
 * @param  requestBodyType the request body type to send, or {@code null} for a
 *                         bodyless call.
 * @param  responseType    the response body type to decode, or {@code null}
 *                         when no body is expected. When {@code elementType} is
 *                         non-null this is the container type (for example
 *                         {@code ClientPage} or {@code List}) the decoded
 *                         elements are collected into.
 * @param  elementType     the element type of a collection or paged response, or
 *                         {@code null} for a scalar response. When present, the
 *                         emitter binds both the container {@code responseType}
 *                         and this element type so the transport codec can decode
 *                         the individual rows.
 * @param  kind            how the payload crosses the wire: an encoded
 *                         exchange, a multipart upload, a streamed download,
 *                         or a reference resolved without sending. Emitters
 *                         classify an operation by this, never by its name.
 * @param  pathBase        what {@code pathTemplate} is relative to: the
 *                         entity's collection path, or the service root for an
 *                         operation served under another resource's path.
 * @author                 Malcolm Rozé
 * @see                    ClientParameter
 * @since                  0.9.0
 */
public record ClientOperationDescriptor(
    String methodName, String method, String pathTemplate, List<ClientParameter> pathParameters,
    List<ClientParameter> queryParameters, @Nullable TypeName requestBodyType, @Nullable TypeName responseType,
    @Nullable TypeName elementType, ClientOperationKind kind, ClientPathBase pathBase) {

    /**
     * Canonical constructor enforcing non-null required components and
     * defensive, order-preserving copies of the parameter lists.
     *
     * @param methodName      the generated client method name.
     * @param method          the HTTP method.
     * @param pathTemplate    the path template.
     * @param pathParameters  the path parameters.
     * @param queryParameters the query parameters.
     * @param requestBodyType the request body type, or {@code null}.
     * @param responseType    the response type, or {@code null}.
     * @param elementType     the collection element type, or {@code null} for a
     *                        scalar response.
     * @param kind            how the payload crosses the wire.
     * @param pathBase        what the path template is relative to.
     */
    public ClientOperationDescriptor {

        Objects.requireNonNull(methodName, "methodName");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(pathBase, "pathBase");
        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(pathTemplate, "pathTemplate");
        pathParameters = Collections.unmodifiableList(new ArrayList<>(pathParameters));
        queryParameters = Collections.unmodifiableList(new ArrayList<>(queryParameters));
    }
}
