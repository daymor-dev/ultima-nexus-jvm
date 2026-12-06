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
 * Exception indicating that a bulk or filtered-write request was
 * syntactically valid but refused by a configured safety policy.
 *
 * <p>
 * Raised when an {@code ENFORCE}-level guard fails — an unfiltered
 * (whole-collection) write without a predicate or {@code
 * ?confirmEmpty=true}, a request missing a mandatory
 * {@code Idempotency-Key} header, or (under {@code Prefer:
 * handling=strict}) a body-driven batch where at least one item
 * failed. The request body is well-formed; the server declines to
 * act on it, so the adapter layer maps this to HTTP 422
 * Unprocessable Entity rather than the 400 Bad Request used for
 * malformed input.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "bulk_safety_violation"}.
 * </p>
 *
 * {@snippet :
 *
 * if (filterRequiredPolicy == BulkSafety.ENFORCE && filter.isEmpty()) {
 *
 *     throw new BulkSafetyViolationException(
 *         "DELETE over an unfiltered collection is a whole-collection write; add a filter predicate"
 *             + " or ?confirmEmpty=true to authorise it");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class BulkSafetyViolationException extends BaseException {

    @Serial
    private static final long serialVersionUID = 7_902_446_311_540_823_115L;

    /**
     * Constructs a new BulkSafetyViolationException with the given
     * message.
     *
     * @param message The error message.
     */
    public BulkSafetyViolationException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new BulkSafetyViolationException with the given
     * message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public BulkSafetyViolationException(final String message, @Nullable final Throwable cause) {

        super("bulk_safety_violation", message, cause);
    }
}
