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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral outbound HTTP request.
 *
 * <p>
 * The immutable carrier the generated output adapter hands to
 * {@link HttpClientPort#send}. It names a logical {@code service} (resolved
 * to a base URL by the active backend's configuration, never a hardcoded
 * URL here), a {@code path} relative to that base, the {@link HttpMethod},
 * an optional {@code body} (the domain object to serialize, {@code null} for
 * bodyless methods such as {@code DELETE}), and request {@code headers}. The
 * body and response wire format are the active backend's concern, so no
 * serializer leaks into the core.
 * </p>
 *
 * {@snippet :
 *
 * HttpRequest create = HttpRequest.of(HttpMethod.POST, "billing", "/invoices", invoice);
 *
 * HttpResponse<Invoice> response = httpClientPort.send(create, Invoice.class);
 * }
 *
 * @param  method  the HTTP method.
 * @param  service the logical service name, resolved to a base URL by the
 *                 active backend's configuration.
 * @param  path    the request path relative to the service base URL.
 * @param  body    the request body to serialize, or {@code null} when the
 *                 method carries no body.
 * @param  headers the request headers, keyed by header name; never
 *                 {@code null}, possibly empty, iteration-order preserved.
 * @author         Malcolm Rozé
 * @see            HttpClientPort
 * @since          0.9.0
 */
public record HttpRequest(
    HttpMethod method, String service, String path, @Nullable Object body, Map<String, String> headers) {

    /**
     * Canonical constructor enforcing non-null required components and a
     * defensive, order-preserving copy of the headers.
     *
     * @param method  the HTTP method.
     * @param service the logical service name.
     * @param path    the request path.
     * @param body    the request body, or {@code null}.
     * @param headers the request headers.
     */
    public HttpRequest {

        Objects.requireNonNull(method, "method");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(headers, "headers");
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
    }

    /**
     * Creates a request with no headers.
     *
     * @param  method  the HTTP method.
     * @param  service the logical service name.
     * @param  path    the request path relative to the service base URL.
     * @param  body    the request body, or {@code null} for a bodyless
     *                 method.
     * @return         the request.
     */
    public static
        HttpRequest of(final HttpMethod method, final String service, final String path, final @Nullable Object body) {

        return new HttpRequest(method, service, path, body, Map.of());
    }
}
