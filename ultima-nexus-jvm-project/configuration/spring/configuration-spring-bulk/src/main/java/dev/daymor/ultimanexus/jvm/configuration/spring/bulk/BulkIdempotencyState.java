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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import org.jspecify.annotations.Nullable;

/**
 * Per-request hand-over between {@link BulkIdempotencyFilter} and
 * {@link BulkIdempotencyInterceptor}, kept as a request attribute.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BulkIdempotencyState {

    /** The request attribute holding the state. */
    static final String ATTRIBUTE = BulkIdempotencyState.class.getName();

    /** The client-supplied key, trimmed. */
    private final String idempotencyKey;

    /** The hex SHA-256 of the request body. */
    private final String bodyHash;

    /** The derived store key, set once the caller is known. */
    private @Nullable String storeKey;

    /** Whether the interceptor answered from the store. */
    private boolean replayed;

    /** Whether the interceptor took the key in the in-flight table, which the filter gives back. */
    private boolean holdsKey;

    /**
     * Creates the state of one request.
     *
     * @param idempotencyKey the client-supplied key.
     * @param bodyHash       the hex SHA-256 of the request body.
     */
    BulkIdempotencyState(final String idempotencyKey, final String bodyHash) {

        this.idempotencyKey = idempotencyKey;
        this.bodyHash = bodyHash;
    }

    String getIdempotencyKey() {

        return idempotencyKey;
    }

    String getBodyHash() {

        return bodyHash;
    }

    @Nullable
    String getStoreKey() {

        return storeKey;
    }

    void setStoreKey(final String derived) {

        this.storeKey = derived;
    }

    boolean isHoldingKey() {

        return holdsKey;
    }

    void markHoldingKey() {

        this.holdsKey = true;
    }

    boolean isReplayed() {

        return replayed;
    }

    void markReplayed() {

        this.replayed = true;
    }
}
