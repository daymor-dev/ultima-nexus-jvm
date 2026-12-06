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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.util.Arrays;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A response remembered for replay: its status, body, content type, the {@code Location} and {@code ETag} it
 * carried (a replayed {@code 201} must still say where the row is), and the hash of the request body it answered,
 * so a repeated key with a different body is told apart from a retry.
 *
 * {@snippet :
 *
 * CachedReactiveResponse cached = new CachedReactiveResponse(200, body, "application/json", "/items/1", null, hash);
 * }
 *
 * @param  status          the HTTP status.
 * @param  bodyBytes       the response body.
 * @param  contentType     the response content type, or {@code null}.
 * @param  location        the {@code Location} header of the response, or {@code null}.
 * @param  etag            the {@code ETag} header of the response, or {@code null}.
 * @param  requestBodyHash the hex SHA-256 of the request body, or {@code null} when not recorded.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record CachedReactiveResponse(
    int status, byte[] bodyBytes, @Nullable String contentType, @Nullable String location, @Nullable String etag,
    @Nullable String requestBodyHash) {

    /**
     * Copies the body so the record stays immutable.
     */
    public CachedReactiveResponse {

        Objects.requireNonNull(bodyBytes, "bodyBytes");
        bodyBytes = Arrays.copyOf(bodyBytes, bodyBytes.length);
    }

    @Override
    public byte[] bodyBytes() {

        return Arrays.copyOf(bodyBytes, bodyBytes.length);
    }
}
