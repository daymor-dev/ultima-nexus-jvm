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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * The replies of the reactive write controllers, each carrying {@code Cache-Control: no-store}.
 *
 * <p>
 * It is the reactive peer of what the blocking controllers do on every write: the reply to a {@code POST},
 * {@code PUT}, {@code PATCH} or {@code DELETE} is the representation of one request and no cache may keep it, so
 * a {@code max-age} the read side grants to the same URL ({@link ReadCachePolicy}) never applies to a write.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class WriteReplies {

    private WriteReplies() {

        // Not instantiable
    }

    /**
     * Builds the {@code 201 Created} reply.
     *
     * @param  body the created representation.
     * @param  <T>  the body type.
     * @return      the reply.
     */
    static <T> ResponseEntity<T> created(final T body) {

        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * Builds the {@code 200 OK} reply of a write that has no validators to publish.
     *
     * @param  body the written representation.
     * @param  <T>  the body type.
     * @return      the reply.
     */
    static <T> ResponseEntity<T> ok(final T body) {

        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * Builds the {@code 204 No Content} reply of a delete or restore.
     *
     * @return the reply.
     */
    static ResponseEntity<Void> noContent() {

        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
