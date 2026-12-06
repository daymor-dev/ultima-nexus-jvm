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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebException;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Base interface for global exception handling in Spring controllers.
 *
 * <p>
 * Implementations of {@code BaseControllerExceptionHandler} intercept
 * {@link BaseException} subclasses thrown by input adapters, convert
 * them into {@link ErrorResponseException} via
 * {@link #adaptBaseException(BaseException)}, and delegate to
 * {@link #handleException(Exception, Object, HttpHeaders,
 * HttpStatusCode, WebRequest)} for final response rendering.
 * </p>
 *
 * {@snippet :
 * @ControllerAdvice
 * public class GlobalExceptionHandler implements BaseControllerExceptionHandler {
 *
 *     @Override
 *     public ResponseEntity<Object> handleException(
 *         Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
 *
 *         return ResponseEntity.status(statusCode).body(body);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface BaseControllerExceptionHandler {

    /**
     * Handles generic exceptions with the provided body, headers, status
     * code, and request.
     *
     * @param  ex         The exception to handle.
     * @param  body       The body of the response.
     * @param  headers    The HTTP headers.
     * @param  statusCode The HTTP status code.
     * @param  request    The web request.
     * @return            ResponseEntity containing the error response.
     */
    @Nullable
    ResponseEntity<Object> handleException(
        Exception ex, @Nullable Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request);

    /**
     * Adapts a {@link BaseException} to an {@link ErrorResponseException}.
     *
     * @param  exception The {@link BaseException} to adapt.
     * @return           The adapted {@link ErrorResponseException}.
     */
    default ErrorResponseException adaptBaseException(final BaseException exception) {

        if (exception instanceof final WebException webException) {

            return new SpringBaseWebAdapterException(webException);
        }
        final WebAdapterException webException = new WebAdapterException(exception);
        return new SpringBaseWebAdapterException(webException);
    }

    /**
     * Handles BaseException and returns an appropriate error response.
     *
     * @param  ex      The exception to handle.
     * @param  request The web request.
     * @return         ResponseEntity containing the error response.
     */
    @Nullable
    @ExceptionHandler(BaseException.class)
    default ResponseEntity<Object> handleBaseException(final BaseException ex, final WebRequest request) {

        final ErrorResponseException errorResponseException = adaptBaseException(ex);

        return handleException(errorResponseException, null, errorResponseException.getHeaders(),
            errorResponseException.getStatusCode(), request);
    }
}
