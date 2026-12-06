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
 * Exception indicating that a conditional-request precondition
 * (RFC 7232) supplied by the caller did not hold against the
 * server-side state at the time the operation was attempted.
 *
 * <p>
 * Raised by write-side input ports when a caller-supplied
 * {@code Predicate} guards the operation and the loaded entity
 * fails it. The framework's PATCH path uses this to back the
 * {@code If-Match} / {@code If-Unmodified-Since} validators —
 * when the inbound header refers to a stale version or timestamp,
 * the predicate returns {@code false} and this exception is
 * raised so the controller layer can map it to HTTP 412
 * Precondition Failed.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "precondition_failed"} and
 * is typically translated into an HTTP 412 Precondition Failed by
 * the adapter layer.
 * </p>
 *
 * {@snippet :
 *
 * if (!precondition.test(loaded)) {
 *
 *     throw new PreconditionFailedException("If-Match header refers to a stale version of the entity");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class PreconditionFailedException extends BaseException {

    @Serial
    private static final long serialVersionUID = 4_198_736_104_521_098_771L;

    /**
     * Constructs a new PreconditionFailedException with the given
     * message.
     *
     * @param message The error message.
     */
    public PreconditionFailedException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new PreconditionFailedException with the given
     * message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public PreconditionFailedException(final String message, @Nullable final Throwable cause) {

        super("precondition_failed", message, cause);
    }
}
