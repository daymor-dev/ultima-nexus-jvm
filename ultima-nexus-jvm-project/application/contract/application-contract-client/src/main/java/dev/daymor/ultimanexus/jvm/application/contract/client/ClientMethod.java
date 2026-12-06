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
 * The HTTP method of a {@link ClientRequest} issued by a generated
 * typed client.
 *
 * <p>
 * A vendor-neutral enum so a generated client and the neutral transport
 * name a method without importing any HTTP library's method type. The
 * active {@link ClientTransport} maps each constant onto its library's own
 * representation. {@code HEAD} is included because the generated client
 * exposes existence checks ({@code existsById}, {@code hasLink}) that the
 * server answers with a bodyless {@code HEAD}.
 * </p>
 *
 * {@snippet :
 *
 * ClientRequest request = ClientRequest.builder(ClientMethod.GET, "companies", "/{id}").pathVariable("id", id).build();
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientRequest
 * @since  0.9.0
 */
public enum ClientMethod {

    /** Retrieve a resource. */
    GET,

    /** Test for a resource's existence without a body. */
    HEAD,

    /** Create a resource. */
    POST,

    /** Replace a resource. */
    PUT,

    /** Partially update a resource. */
    PATCH,

    /** Remove a resource. */
    DELETE
}
