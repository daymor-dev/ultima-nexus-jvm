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

import java.net.HttpURLConnection;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.OwnershipUnavailableException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldReadException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebAdapterException} status mapping from
 * application exceptions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebAdapterExceptionTest {

    /** The owned entity whose ownership scope is unavailable. */
    private static final String ENTITY = "Note";

    /** A class-name fragment that must never reach a client message. */
    private static final String EXCEPTION_WORD = "Exception";

    /** Entity name used in NotFoundException tests. */
    private static final String COMPANY_ENTITY = "Company";

    /** Validation message used in InvalidInputException tests. */
    private static final String NAME_REQUIRED = "Name is required";

    /** Error code for generic base exceptions. */
    private static final String GENERIC_ERROR_CODE = "generic_error";

    /** Message used in DomainInvariantException tests. */
    private static final String NEGATIVE_PRICE = "price must not be negative";

    /** HTTP 422 — no constant in {@link HttpURLConnection}. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    @Nested
    class FindStatusTests {

        @Test
        void shouldMapToNotFoundWhenNotFoundExceptionProvided() {

            // Arrange
            final NotFoundException notFound = new NotFoundException(COMPANY_ENTITY, 123);

            // Act
            final WebAdapterException exception = new WebAdapterException(notFound);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
            assertThat(exception.getCode()).isEqualTo("not_found");
        }

        @Test
        void shouldMapToBadRequestWhenInvalidInputExceptionProvided() {

            // Arrange
            final InvalidInputException invalidInput = new InvalidInputException(NAME_REQUIRED);

            // Act
            final WebAdapterException exception = new WebAdapterException(invalidInput);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
            assertThat(exception.getCode()).isEqualTo("invalid_input");
        }

        @Test
        void shouldMapToUnprocessableEntityWhenDomainInvariantExceptionProvided() {

            // Arrange
            final DomainInvariantException invariant = new DomainInvariantException(NEGATIVE_PRICE);

            // Act
            final WebAdapterException exception = new WebAdapterException(invariant);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HTTP_UNPROCESSABLE_ENTITY);
            assertThat(exception.getCode()).isEqualTo("domain_invariant");
            assertThat(exception.getMessage()).isEqualTo(NEGATIVE_PRICE);
        }

        @Test
        void shouldMapToForbiddenWhenRestrictedFieldWriteExceptionProvided() {

            // Arrange
            final RestrictedFieldWriteException denied = new RestrictedFieldWriteException("salary");

            // Act
            final WebAdapterException exception = new WebAdapterException(denied);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_FORBIDDEN);
            assertThat(exception.getCode()).isEqualTo("restricted_field_write");
        }

        @Test
        void shouldMapToForbiddenWhenSubjectAccessIsDenied() {

            // Act
            final WebAdapterException exception = new WebAdapterException(new SubjectAccessDeniedException());

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_FORBIDDEN);
            assertThat(exception.getCode()).isEqualTo("subject_access_denied");
        }

        @Test
        void shouldMapToUnauthorizedWhenNobodyIsSignedInToSubjectRequest() {

            // Act
            final WebAdapterException exception = new WebAdapterException(new SubjectAuthenticationRequiredException());

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_UNAUTHORIZED);
        }

        @Test
        void shouldMapToBadRequestWhenTheRequestNamesNoTenant() {

            // Act
            final WebAdapterException exception = new WebAdapterException(new TenantRequiredException());

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
        }

        @Test
        void shouldMapToForbiddenWhenRestrictedFieldReadExceptionProvided() {

            // Arrange
            final RestrictedFieldReadException denied = new RestrictedFieldReadException("taxId");

            // Act
            final WebAdapterException exception = new WebAdapterException(denied);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_FORBIDDEN);
            assertThat(exception.getCode()).isEqualTo("restricted_field_read");
        }

        // A read that cannot be narrowed is refused, not served unnarrowed and not answered as an internal fault.
        @Test
        void shouldMapToServiceUnavailableWhenOwnershipUnavailableExceptionProvided() {

            // Arrange
            final OwnershipUnavailableException unavailable = new OwnershipUnavailableException(ENTITY);

            // Act
            final WebAdapterException exception = new WebAdapterException(unavailable);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_UNAVAILABLE);
            assertThat(exception.getCode()).isEqualTo("ownership_unavailable");
            assertThat(exception.getMessage()).contains(ENTITY).doesNotContain(EXCEPTION_WORD);
        }

        // RFC 9110 section 15.6.2: the server lacks the functionality (reading the stored row) the request needs.
        @Test
        void shouldMapToNotImplementedWhenPreconditionNotSupportedExceptionProvided() {

            // Arrange
            final PreconditionNotSupportedException unsupported = new PreconditionNotSupportedException(ENTITY);

            // Act
            final WebAdapterException exception = new WebAdapterException(unsupported);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_IMPLEMENTED);
            assertThat(exception.getCode()).isEqualTo("precondition_not_supported");
            assertThat(exception.getMessage()).contains(ENTITY).doesNotContain(EXCEPTION_WORD);
        }

        @Test
        void shouldMapToInternalErrorWhenGenericExceptionProvided() {

            // Arrange
            final BaseException generic = new StubBaseException(GENERIC_ERROR_CODE, "Something broke");

            // Act
            final WebAdapterException exception = new WebAdapterException(generic);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_INTERNAL_ERROR);
            assertThat(exception.getCode()).isEqualTo(GENERIC_ERROR_CODE);
        }

        @Test
        void shouldPreserveOriginalStatusWhenWebExceptionProvided() {

            // Arrange
            final WebException webException = new WebAdapterException(new NotFoundException("Entity"));

            // Act
            final WebAdapterException exception = new WebAdapterException(webException);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
        }
    }

    @Nested
    class CauseTests {

        @Test
        void shouldSetNullCauseWhenSingleArgConstructorUsed() {

            // Arrange
            final NotFoundException notFound = new NotFoundException(COMPANY_ENTITY);

            // Act
            final WebAdapterException exception = new WebAdapterException(notFound);

            // Assert
            assertThat(exception.getCause()).isNull();
        }

        @Test
        void shouldPreserveCauseWhenTwoArgConstructorUsed() {

            // Arrange
            final NotFoundException notFound = new NotFoundException(COMPANY_ENTITY);
            final RuntimeException cause = new RuntimeException("root cause");

            // Act
            final WebAdapterException exception = new WebAdapterException(notFound, cause);

            // Assert
            assertThat(exception.getCause()).isEqualTo(cause);
        }
    }

    @Nested
    class MessageTests {

        @Test
        void shouldPreserveOriginalMessageWhenAdapted() {

            // Arrange
            final InvalidInputException invalidInput = new InvalidInputException(NAME_REQUIRED);

            // Act
            final WebAdapterException exception = new WebAdapterException(invalidInput);

            // Assert
            assertThat(exception.getMessage()).isEqualTo(NAME_REQUIRED);
        }
    }

    /**
     * Concrete subclass for testing the default switch branch.
     */
    private static final class StubBaseException extends BaseException {

        private static final long serialVersionUID = 1L;

        StubBaseException(final String code, final String message) {

            super(code, message);
        }
    }
}
