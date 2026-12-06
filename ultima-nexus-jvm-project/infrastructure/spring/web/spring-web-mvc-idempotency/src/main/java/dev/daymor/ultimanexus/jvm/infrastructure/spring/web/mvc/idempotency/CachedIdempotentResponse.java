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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Cached representation of an idempotent write response, keyed in
 * {@link IdempotencyStore} by the client-supplied
 * {@code Idempotency-Key} request header.
 *
 * <p>
 * Stores the HTTP status, the serialized response body bytes, the
 * outbound {@code Content-Type} (so the replayed response carries
 * the same media type as the original), and an optional hex SHA-256
 * digest of the inbound request body.
 * </p>
 *
 * <p>
 * Both the single-resource write path and the bulk path supply the
 * request-body hash so the filter can detect key reuse with a
 * different body and reject with {@code 422 Unprocessable Content}
 * per the IETF draft. A {@code null} hash means "no collision check"
 * and a replay always succeeds for a matching key; only entries
 * written by an earlier release can carry it.
 * </p>
 *
 * @param  status          the HTTP status of the original
 *                         response.
 * @param  bodyBytes       the serialized response body bytes
 *                         (defensively copied; never {@code null};
 *                         may be empty).
 * @param  contentType     the outbound {@code Content-Type}
 *                         header value, or {@code null} when none
 *                         was set.
 * @param  requestBodyHash the hex SHA-256 digest of the inbound
 *                         request body, or {@code null} when the
 *                         caching path performs no body-collision
 *                         check (entries from an earlier release).
 * @author                 Malcolm Rozé
 * @see                    IdempotencyStore
 * @see                    IdempotencyKeyFilter
 * @since                  0.9.0
 */
public record CachedIdempotentResponse(
    int status, byte[] bodyBytes, @Nullable String contentType, @Nullable String requestBodyHash) {

    /**
     * Canonical constructor — defensively copies {@code bodyBytes}.
     */
    public CachedIdempotentResponse {

        Objects.requireNonNull(bodyBytes, "bodyBytes");
        bodyBytes = Arrays.copyOf(bodyBytes, bodyBytes.length);
    }

    /**
     * Returns a defensive copy of the cached response body bytes
     * (the canonical accessor would expose the internal array).
     *
     * @return the body bytes.
     */
    @Override
    public byte[] bodyBytes() {

        return Arrays.copyOf(bodyBytes, bodyBytes.length);
    }
}
