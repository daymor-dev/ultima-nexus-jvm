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

package dev.daymor.ultimanexus.jvm.adapter.input.web.exception;

import java.io.Serial;
import java.net.HttpURLConnection;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.BulkUpsertNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;
import dev.daymor.ultimanexus.jvm.application.exception.FileSizeExceededException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;
import dev.daymor.ultimanexus.jvm.application.exception.MappedError;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.OwnershipUnavailableException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.RangeNotSatisfiableException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldReadException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TransitionRejectedException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedFileTypeException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

/**
 * Adapter that converts a {@link BaseException} into a {@link WebException}
 * with the appropriate HTTP status code.
 *
 * <p>
 * {@code WebAdapterException} inspects the type of the incoming
 * {@link BaseException} and maps it to the corresponding HTTP status:
 * {@link NotFoundException} becomes {@code 404},
 * {@link InvalidInputException} and
 * {@link InvalidPatchOperationException} become {@code 400},
 * {@link BulkSafetyViolationException},
 * {@link BulkUpsertNotSupportedException}, and
 * {@link DomainInvariantException} become {@code 422},
 * {@link UnsupportedPatchStrategyException} becomes {@code 415},
 * {@link UnsupportedFileTypeException} becomes {@code 415},
 * {@link FileSizeExceededException} becomes {@code 413},
 * {@link PreconditionFailedException} becomes {@code 412},
 * {@link TransitionRejectedException} becomes {@code 409},
 * {@link RestrictedFieldWriteException} and
 * {@link RestrictedFieldReadException} become {@code 403},
 * {@link OwnershipUnavailableException} becomes {@code 503}, and
 * any other exception defaults to {@code 500}. If the exception is
 * already a {@link WebException}, its original status is preserved. A class carrying
 * {@link ErrorMapping} answers with the status, code and wording it
 * names instead.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     service.findById(id);
 * } catch (NotFoundException e) {
 *
 *     throw new WebAdapterException(e);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    WebException
 * @see    BaseException
 * @see    NotFoundException
 * @see    InvalidInputException
 * @see    InvalidPatchOperationException
 * @see    BulkSafetyViolationException
 * @see    BulkUpsertNotSupportedException
 * @see    DomainInvariantException
 * @see    UnsupportedPatchStrategyException
 * @see    TransitionRejectedException
 * @see    RestrictedFieldWriteException
 * @since  0.9.0
 */
public class WebAdapterException extends WebException {

    @Serial
    private static final long serialVersionUID = 5179042422783395902L;

    /** HTTP 422 Unprocessable Entity — no constant in {@link HttpURLConnection}. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /** HTTP 416 Range Not Satisfiable — no constant in {@link HttpURLConnection}. */
    private static final int HTTP_RANGE_NOT_SATISFIABLE = 416;

    /** HTTP 413 Content Too Large — no constant in {@link HttpURLConnection}. */
    private static final int HTTP_CONTENT_TOO_LARGE = 413;

    /**
     * Constructs a new WebAdapterException with the given BaseException.
     *
     * @param exception The BaseException to adapt.
     */
    public WebAdapterException(final BaseException exception) {

        this(exception, null);
    }

    /**
     * Constructs a new WebAdapterException with the given BaseException and
     * throwable cause.
     *
     * @param exception The BaseException to adapt.
     * @param cause     The cause of the exception as a Throwable, can be null.
     */
    public WebAdapterException(final BaseException exception, final @Nullable Throwable cause) {

        super(findStatus(exception), codeOf(exception), messageOf(exception), cause);
    }

    private static String codeOf(final BaseException exception) {

        return MappedError.of(exception).map(MappedError::code).orElseGet(exception::getCode);
    }

    private static String messageOf(final BaseException exception) {

        return MappedError.of(exception).map(MappedError::message).orElseGet(exception::getMessage);
    }

    private static int findStatus(final BaseException exception) {

        return MappedError.of(exception).map(MappedError::status).orElseGet(() -> defaultStatus(exception));
    }

    private static int defaultStatus(final BaseException exception) {

        return switch (exception) {

            case final WebException webException -> webException.getStatus();

            case NotFoundException _ -> HttpURLConnection.HTTP_NOT_FOUND;
            case InvalidInputException _ -> HttpURLConnection.HTTP_BAD_REQUEST;
            case TenantRequiredException _ -> HttpURLConnection.HTTP_BAD_REQUEST;
            case InvalidPatchOperationException _ -> HttpURLConnection.HTTP_BAD_REQUEST;
            case BulkSafetyViolationException _ -> HTTP_UNPROCESSABLE_ENTITY;
            case BulkUpsertNotSupportedException _ -> HTTP_UNPROCESSABLE_ENTITY;
            case DomainInvariantException _ -> HTTP_UNPROCESSABLE_ENTITY;
            case UnsupportedPatchStrategyException _ -> HttpURLConnection.HTTP_UNSUPPORTED_TYPE;
            case PreconditionFailedException _ -> HttpURLConnection.HTTP_PRECON_FAILED;
            case PreconditionNotSupportedException _ -> HttpURLConnection.HTTP_NOT_IMPLEMENTED;
            case RangeNotSatisfiableException _ -> HTTP_RANGE_NOT_SATISFIABLE;
            case UnsupportedFileTypeException _ -> HttpURLConnection.HTTP_UNSUPPORTED_TYPE;
            case FileSizeExceededException _ -> HTTP_CONTENT_TOO_LARGE;
            case TransitionRejectedException _ -> HttpURLConnection.HTTP_CONFLICT;
            case ErasureWithheldException _ -> HttpURLConnection.HTTP_CONFLICT;
            case RestrictedFieldWriteException _ -> HttpURLConnection.HTTP_FORBIDDEN;
            case RestrictedFieldReadException _ -> HttpURLConnection.HTTP_FORBIDDEN;
            case RowOwnershipViolationException _ -> HttpURLConnection.HTTP_FORBIDDEN;
            case SubjectAuthenticationRequiredException _ -> HttpURLConnection.HTTP_UNAUTHORIZED;
            case SubjectAccessDeniedException _ -> HttpURLConnection.HTTP_FORBIDDEN;
            case OwnershipUnavailableException _ -> HttpURLConnection.HTTP_UNAVAILABLE;
            default -> HttpURLConnection.HTTP_INTERNAL_ERROR;
        };
    }
}
