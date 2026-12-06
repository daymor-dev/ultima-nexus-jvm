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

import java.io.Serial;
import java.time.Duration;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when a generated typed client's call fails.
 *
 * <p>
 * The vendor-neutral failure the active {@link ClientTransport} raises for a
 * transport error or a non-success status, so a caller never catches an HTTP
 * library's own exception type. When the failed response carried an RFC 9457
 * problem document, the transport decodes it and attaches it as
 * {@link #problemDetail()} and records the {@link #status()}; the problem's
 * machine-readable {@link #problemCode()} and a {@code Retry-After} header's
 * {@link #retryAfter()} are exposed directly. A pure transport failure
 * (connection refused, timeout) leaves all of them absent.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     CompanyResponse company = client.findById(id);
 * } catch (ClientException exception) {
 *
 *     if (exception.status() == 404) {
 *
 *         return Optional.empty();
 *     }
 *     throw exception;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @see    ClientProblemDetail
 * @since  0.9.0
 */
public class ClientException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The HTTP status code of the failed response, or {@code null}. */
    private final transient @Nullable Integer responseStatus;

    /** The decoded problem document, or {@code null}. */
    private final transient @Nullable ClientProblemDetail problem;

    /** The delay the {@code Retry-After} header asked for, or {@code null}. */
    private final transient @Nullable Duration retryDelay;

    /**
     * Creates an exception for a pure transport failure with no response.
     *
     * @param message the detail message.
     * @param cause   the underlying transport or serialization failure.
     */
    public ClientException(final String message, final Throwable cause) {

        super(message, cause);
        this.responseStatus = null;
        this.problem = null;
        this.retryDelay = null;
    }

    /**
     * Creates an exception for a non-success response, carrying its status
     * and any decoded problem document.
     *
     * @param message       the detail message.
     * @param status        the HTTP status code of the failed response.
     * @param problemDetail the decoded problem document, or {@code null} when
     *                      the response carried none.
     * @param retryAfter    the delay of the response's {@code Retry-After}
     *                      header, or {@code null} when it carried none.
     */
    public ClientException(
        final String message, final int status, final @Nullable ClientProblemDetail problemDetail,
        final @Nullable Duration retryAfter) {

        super(message);
        this.responseStatus = status;
        this.problem = problemDetail;
        this.retryDelay = retryAfter;
    }

    /**
     * Returns the HTTP status code of the failed response, or {@code null}
     * when the failure was a pure transport error with no response.
     *
     * @return the status code, or {@code null}.
     */
    public @Nullable Integer status() {

        return responseStatus;
    }

    /**
     * Returns the decoded RFC 9457 problem document, or {@code null} when the
     * failed response carried none (or the failure was a transport error).
     *
     * @return the problem document, or {@code null}.
     */
    public @Nullable ClientProblemDetail problemDetail() {

        return problem;
    }

    /**
     * Returns the problem document's machine-readable {@code code}, or
     * {@code null} when the response carried no problem document or no code.
     *
     * @return the problem code, or {@code null}.
     */
    public @Nullable String problemCode() {

        if (problem == null) {

            return null;
        }
        return problem.code();
    }

    /**
     * Returns the delay the response's {@code Retry-After} header asked for,
     * or {@code null} when it carried none.
     *
     * @return the delay, or {@code null}.
     */
    public @Nullable Duration retryAfter() {

        return retryDelay;
    }
}
