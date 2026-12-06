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

import java.io.Serial;

import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebError;
import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebException;

/**
 * Adapter that converts a {@link WebException} into a Spring
 * {@link ErrorResponseException} carrying an RFC 9457
 * {@code ProblemDetail}.
 *
 * <p>
 * The constructor extracts the HTTP status, error code, message, type
 * URI, and additional properties from the {@link WebError} produced by
 * {@link WebException#toError()} and maps them to a
 * {@code ProblemDetail} understood by the Spring error-handling
 * infrastructure.
 * </p>
 *
 * {@snippet :
 * WebException webException = new WebAdapterException(new NotFoundException(Company.class, 123L));
 * throw new SpringBaseWebAdapterException(webException);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebException
 * @see    ErrorResponseException
 * @since  0.9.0
 */
public class SpringBaseWebAdapterException extends ErrorResponseException {

    @Serial
    private static final long serialVersionUID = 8613238927040534044L;

    /**
     * Adapt a {@link WebException} to a {@link ErrorResponseException}.
     *
     * @param exception the {@link WebException} to adapt.
     */
    public SpringBaseWebAdapterException(final WebException exception) {

        super(HttpStatusCode.valueOf(exception.getStatus()), convertProblemDetail(exception.toError()),
            exception.getCause());
    }

    /**
     * Convert the given {@link WebError} to {@link ProblemDetail}.
     *
     * @param  webError the {@link WebError} to convert.
     * @return          the converted {@link ProblemDetail}.
     */
    private static ProblemDetail convertProblemDetail(final WebError webError) {

        final HttpStatusCode status = HttpStatusCode.valueOf(webError.getStatus());
        final ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, webError.getMessage());
        detail.setType(webError.getType());
        detail.setTitle(webError.getCode());
        detail.setProperties(webError.getProperties());
        detail.setProperty(ProblemMembers.CODE, webError.getCode());
        return detail;
    }
}
