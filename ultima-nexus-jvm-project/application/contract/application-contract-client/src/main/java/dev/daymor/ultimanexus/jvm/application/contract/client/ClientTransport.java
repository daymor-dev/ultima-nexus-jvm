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

/**
 * The single seam a generated typed client calls to issue an HTTP request.
 *
 * <p>
 * A generated {@code {Entity}Client} depends only on this port and the
 * generated request / response DTOs — never on Spring or any HTTP library — so
 * the same client runs unchanged against every transport. The framework ships
 * two: a Spring {@code RestClient} transport for a client used inside a Spring
 * application (the fullstack-monorepo case) and a JDK {@code HttpClient}
 * transport with no Spring dependency (the standalone / multi-repo case). A
 * consumer may supply its own by implementing this one method.
 * </p>
 *
 * <p>
 * The implementation resolves the {@link ClientRequest#service()} logical name
 * to a base URL from its configuration, substitutes and encodes the path
 * variables into the {@link ClientRequest#pathTemplate()}, appends the query
 * parameters, serializes the body, sends the request, and deserializes a
 * success body into {@link ClientRequest#responseType()}. On a non-success
 * status it decodes any RFC 9457 problem document and throws a
 * {@link ClientException} carrying the status and that document; on a transport
 * failure it throws a {@link ClientException} with the underlying cause.
 * </p>
 *
 * <p>
 * This is the Apple {@code ClientTransport} / OpenAPI-Generator swappable-HTTP
 * pattern applied to the framework's own model-driven client generation: the
 * generated code is transport-agnostic, the transport is a single pluggable
 * bean.
 * </p>
 *
 * {@snippet :
 *
 * ClientRequest request = ClientRequest.builder(ClientMethod.GET, "companies", "/{id}")
 *     .pathVariable("id", id)
 *     .responseType(CompanyResponse.class)
 *     .build();
 *
 * ClientResponse response = transport.send(request);
 *
 * CompanyResponse company = (CompanyResponse) response.body();
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientRequest
 * @see    ClientResponse
 * @see    ClientMiddleware
 * @since  0.9.0
 */
@FunctionalInterface
public interface ClientTransport {

    /**
     * Sends a request and returns the deserialized response.
     *
     * @param  request         the request to send, never {@code null}.
     * @return                 the response, never {@code null}; its body is
     *                         {@code null} when the response carried none.
     * @throws ClientException when the call fails with a transport error or a
     *                         non-success status.
     */
    ClientResponse send(ClientRequest request);
}
