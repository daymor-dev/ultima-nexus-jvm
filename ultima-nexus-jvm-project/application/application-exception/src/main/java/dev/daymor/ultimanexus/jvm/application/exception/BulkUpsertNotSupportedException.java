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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that a bulk-create request asked for
 * duplicate-resolution (upsert) semantics that the framework does
 * not yet implement.
 *
 * <p>
 * Raised when a {@code SAVE_ALL} request carries
 * {@code Prefer: resolution=merge-duplicates} or
 * {@code resolution=ignore-duplicates} — both valid RFC 7240
 * preferences whose handling requires a natural key the framework
 * cannot currently consult on the write path. The request is
 * understood but cannot be fulfilled, so the adapter layer maps
 * this to HTTP 422 Unprocessable Entity.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "bulk_upsert_not_supported"}.
 * </p>
 *
 * {@snippet :
 *
 * if (upsertResolutionRequested) {
 *
 *     throw new BulkUpsertNotSupportedException(
 *         "Prefer: resolution=merge-duplicates requires a business key on the entity; bulk upsert is not yet"
 *             + " supported — omit the directive to create the items unconditionally");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class BulkUpsertNotSupportedException extends BaseException {

    @Serial
    private static final long serialVersionUID = 4_178_290_561_447_902_063L;

    /**
     * Constructs a new BulkUpsertNotSupportedException with the given
     * message.
     *
     * @param message The error message.
     */
    public BulkUpsertNotSupportedException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new BulkUpsertNotSupportedException with the given
     * message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public BulkUpsertNotSupportedException(final String message, @Nullable final Throwable cause) {

        super("bulk_upsert_not_supported", message, cause);
    }
}
