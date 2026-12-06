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
 * A vendor-neutral outbound HTTP response.
 *
 * <p>
 * The immutable carrier {@link HttpClientPort#send} returns. It exposes the
 * numeric {@code status}, the deserialized {@code body} (of the type the
 * caller requested, {@code null} when the response carried no body), and the
 * response {@code headers}. The active backend deserializes the wire body
 * into the requested type, so no serializer or HTTP-library type leaks into
 * the core.
 * </p>
 *
 * {@snippet :
 * HttpResponse<Invoice> response = httpClientPort.send(request, Invoice.class);
 *
 * if (response.status() == 201) {
 *
 *     Invoice created = response.body();
 * }
 * }
 *
 * @param  <T>     the deserialized body type.
 * @param  status  the numeric HTTP status code.
 * @param  body    the deserialized response body, or {@code null} when the
 *                 response carried no body.
 * @param  headers the response headers, keyed by header name; never
 *                 {@code null}, possibly empty, iteration-order preserved.
 * @author         Malcolm Rozé
 * @see            HttpClientPort
 * @since          0.9.0
 */
public record HttpResponse<T>(int status, @Nullable T body, Map<String, String> headers) {

    /**
     * Canonical constructor enforcing non-null headers and a defensive,
     * order-preserving copy of them.
     *
     * @param status  the numeric HTTP status code.
     * @param body    the deserialized response body, or {@code null}.
     * @param headers the response headers.
     */
    public HttpResponse {

        Objects.requireNonNull(headers, "headers");
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
    }

    /**
     * Creates a response with no headers.
     *
     * @param  status the numeric HTTP status code.
     * @param  body   the deserialized response body, or {@code null}.
     * @param  <T>    the body type.
     * @return        the response.
     */
    public static <T> HttpResponse<T> of(final int status, final @Nullable T body) {

        return new HttpResponse<>(status, body, Map.of());
    }
}
