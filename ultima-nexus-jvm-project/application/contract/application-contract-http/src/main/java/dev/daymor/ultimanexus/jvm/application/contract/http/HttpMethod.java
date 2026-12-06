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

package dev.daymor.ultimanexus.jvm.application.contract.http;

/**
 * The HTTP method of an outbound {@link HttpRequest}.
 *
 * <p>
 * A vendor-neutral enum so the core and the generated output adapter
 * name a method without importing any HTTP client's method type. The
 * active {@link HttpClientPort} implementation maps each constant onto
 * its library's own representation.
 * </p>
 *
 * {@snippet :
 *
 * HttpRequest request = HttpRequest.of(HttpMethod.POST, "/invoices", invoice);
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpRequest
 * @since  0.9.0
 */
public enum HttpMethod {

    /** Retrieve a resource. */
    GET,

    /** Create a resource. */
    POST,

    /** Replace a resource. */
    PUT,

    /** Partially update a resource. */
    PATCH,

    /** Remove a resource. */
    DELETE
}
