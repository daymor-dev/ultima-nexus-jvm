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

import java.io.Serial;

/**
 * Thrown when an outbound HTTP call fails.
 *
 * <p>
 * The vendor-neutral failure the active {@link HttpClientPort} raises for a
 * transport error or a non-success status, so callers and the generated
 * adapter never catch an HTTP library's own exception type. The active
 * backend translates its library exception into this one.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     httpClientPort.send(request, Invoice.class);
 * } catch (HttpClientException exception) {
 *
 *     log.error("billing call failed", exception);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientPort
 * @since  0.9.0
 */
public class HttpClientException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** How deep a cause chain is searched, so a cyclic or runaway chain still ends. */
    private static final int MAX_CAUSE_DEPTH = 32;

    /**
     * Creates an exception with a message.
     *
     * @param message the detail message.
     */
    public HttpClientException(final String message) {

        super(message);
    }

    /**
     * Creates an exception with a message and cause.
     *
     * @param message the detail message.
     * @param cause   the underlying transport or serialization failure.
     */
    public HttpClientException(final String message, final Throwable cause) {

        super(message, cause);
    }

    /**
     * Returns whether an outbound HTTP call's failure is what {@code failure}
     * reports, at any depth of its cause chain.
     *
     * <p>
     * An inbound surface answering a request reads this to tell a dependency's
     * failure from its own: the request was sound, a service it relies on was
     * not. The call's failure is often wrapped on its way up — by a proxy, a
     * reactive operator, a transaction — so the whole chain is searched, not
     * only the outermost exception.
     * </p>
     *
     * {@snippet :
     *
     * boolean upstream = HttpClientException.isCauseOf(failure); // true for a wrapped call failure
     * }
     *
     * @param  failure the failure an operation raised.
     * @return         {@code true} when an {@code HttpClientException} is in
     *                 the chain.
     */
    public static boolean isCauseOf(final Throwable failure) {

        Throwable cause = failure;

        for (int depth = 0; cause != null && depth < MAX_CAUSE_DEPTH; depth++) {

            if (cause instanceof HttpClientException) {

                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
