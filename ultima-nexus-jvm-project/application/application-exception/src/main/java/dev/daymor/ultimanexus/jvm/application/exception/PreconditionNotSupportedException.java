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
 * Exception indicating that a caller sent a conditional request (RFC 9110 section 13.1) against a resource whose
 * store cannot evaluate it.
 *
 * <p>
 * Evaluating {@code If-Match} or {@code If-Unmodified-Since} means reading the stored row to compare its version or
 * last-modified instant with the caller's. A store with no read side (a messaging or HTTP-client output adapter)
 * cannot do that, and must neither pretend the precondition held nor fail with an internal error. The request is
 * understood but the server lacks the functionality to fulfil it, so the adapter layer maps this to HTTP 501 Not
 * Implemented (RFC 9110 section 15.6.2); the caller repeats the write without the conditional header.
 * </p>
 *
 * <p>
 * Carries the fixed error code {@code "precondition_not_supported"}. The message never names the store.
 * </p>
 *
 * {@snippet :
 *
 * throw new PreconditionNotSupportedException("Pulse");
 * }
 *
 * @author Malcolm Rozé
 * @see    PreconditionFailedException
 * @since  0.9.0
 */
public class PreconditionNotSupportedException extends BaseException {

    @Serial
    private static final long serialVersionUID = 6_351_904_227_718_450_193L;

    /**
     * Constructs the exception for a resource that cannot honour a conditional request.
     *
     * @param resource The name of the resource the request addressed.
     */
    public PreconditionNotSupportedException(final String resource) {

        this(resource, null);
    }

    /**
     * Constructs the exception for a resource that cannot honour a conditional request, with a cause.
     *
     * @param resource The name of the resource the request addressed.
     * @param cause    The cause of the exception as a Throwable.
     */
    public PreconditionNotSupportedException(final String resource, @Nullable final Throwable cause) {

        super("precondition_not_supported",
            "Conditional requests (If-Match, If-Unmodified-Since) are not supported on "
                + resource
                + "; repeat the request without them",
            cause);
    }
}
