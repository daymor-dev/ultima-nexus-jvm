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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral response {@link ClientTransport#send} returns to a
 * generated typed client.
 *
 * <p>
 * The immutable carrier exposes the numeric {@code status}, the response
 * {@code headers}, and the {@code body} already deserialized into the type the
 * {@link ClientRequest} requested ({@code null} when the response carried no
 * body, for example a {@code 204} or a {@code HEAD}). The active transport
 * performs the deserialization, so no serializer or HTTP-library type leaks
 * into the generated client, which simply casts {@link #body()} to its
 * declared return type.
 * </p>
 *
 * {@snippet :
 *
 * ClientResponse response = transport.send(request);
 *
 * if (response.isSuccess()) {
 *
 *     CompanyResponse company = (CompanyResponse) response.body();
 * }
 * }
 *
 * @param  status  the numeric HTTP status code.
 * @param  headers the response headers, keyed by header name; never
 *                 {@code null}, possibly empty, iteration-order preserved.
 * @param  body    the deserialized response body, or {@code null} when the
 *                 response carried no body.
 * @author         Malcolm Rozé
 * @see            ClientTransport
 * @since          0.9.0
 */
public record ClientResponse(int status, Map<String, String> headers, @Nullable Object body) {

    /** The lowest 2xx status code (inclusive). */
    private static final int SUCCESS_LOWEST = 200;

    /** The lowest 3xx status code (exclusive upper bound for success). */
    private static final int SUCCESS_UPPER_EXCLUSIVE = 300;

    /**
     * Canonical constructor enforcing non-null headers and a defensive,
     * order-preserving copy of them.
     *
     * @param status  the numeric HTTP status code.
     * @param headers the response headers.
     * @param body    the deserialized response body, or {@code null}.
     */
    public ClientResponse {

        Objects.requireNonNull(headers, "headers");
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
    }

    /**
     * Creates a response with no headers.
     *
     * @param  status the numeric HTTP status code.
     * @param  body   the deserialized response body, or {@code null}.
     * @return        the response.
     */
    public static ClientResponse of(final int status, final @Nullable Object body) {

        return new ClientResponse(status, Map.of(), body);
    }

    /**
     * Returns whether the status is a 2xx success.
     *
     * @return {@code true} when {@code 200 <= status < 300}.
     */
    public boolean isSuccess() {

        return status >= SUCCESS_LOWEST && status < SUCCESS_UPPER_EXCLUSIVE;
    }
}
