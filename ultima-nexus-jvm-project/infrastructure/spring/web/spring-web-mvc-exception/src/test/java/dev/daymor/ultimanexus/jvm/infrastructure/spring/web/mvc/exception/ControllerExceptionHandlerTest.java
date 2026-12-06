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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception;

import java.sql.SQLException;

import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ControllerExceptionHandler} MVC exception handling
 * of application-level exceptions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ControllerExceptionHandlerTest {

    /** The handler under test. */
    private ControllerExceptionHandler handler;

    /** The web request used in tests. */
    private WebRequest webRequest;

    @BeforeEach
    void setUp() {

        final ValidationProblemDetailFactory factory
            = new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS));
        handler = new ControllerExceptionHandler(factory);
        webRequest = new ServletWebRequest(new MockHttpServletRequest());
    }

    @Nested
    class HandleExceptionTests {

        @Test
        void shouldReturnResponseEntityWhenHandleExceptionCalled() {

            // Arrange
            final Exception ex = new RuntimeException("test error");

            // Act
            final ResponseEntity<Object> result
                = handler.handleException(ex, "error body", new HttpHeaders(), HttpStatus.BAD_REQUEST, webRequest);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    @Nested
    class HandleUnreadableBodyTests {

        @Test
        void shouldAnswerBadRequestNamingTheFieldWhenTheBodyCarriesMaskedValue() {

            final InvalidInputException refusal = new InvalidInputException("Field 'taxId' holds a masked value");
            final HttpMessageNotReadableException unreadable
                = new HttpMessageNotReadableException("unreadable", refusal, new MockHttpInputMessage(new byte[0]));

            final ResponseEntity<Object> result = handler.handleHttpMessageNotReadable(unreadable, new HttpHeaders(),
                HttpStatus.BAD_REQUEST, webRequest);

            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(result.getBody()).isInstanceOf(ProblemDetail.class);
            assertThat(((ProblemDetail) result.getBody()).getDetail()).contains("taxId");
        }
    }

    @Nested
    class HandleBaseExceptionTests {

        @Test
        void shouldReturnNotFoundWhenNotFoundExceptionHandled() {

            // Arrange
            final NotFoundException exception = new NotFoundException("Company");

            // Act
            final ResponseEntity<Object> result = handler.handleBaseException(exception, webRequest);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        void shouldReturnBadRequestWhenInvalidInputHandled() {

            // Arrange
            final InvalidInputException exception = new InvalidInputException("bad input");

            // Act
            final ResponseEntity<Object> result = handler.handleBaseException(exception, webRequest);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Verifies that JPA's {@link OptimisticLockException} (and
     * Hibernate's {@code StaleObjectStateException} which transitively
     * extends it) is surfaced as an RFC 9457 {@code application/problem+json}
     * body with HTTP 409 Conflict, the documented "Optimistic lock failure"
     * title, and a concurrent-modification detail string. Would regress if
     * the {@code @ExceptionHandler} mapping is dropped or the problem body
     * loses its title / detail wiring.
     */
    @Nested
    class HandleOptimisticLockExceptionTests {

        @Test
        void shouldReturnConflictProblemWhenOptimisticLockExceptionHandled() {

            // Arrange
            final OptimisticLockException exception = new OptimisticLockException("stale row");

            // Act
            final ResponseEntity<Object> result
                = new JpaOptimisticLockAdvice().handleOptimisticLockException(exception);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(result.getBody()).isInstanceOf(ProblemDetail.class);
            final ProblemDetail body = (ProblemDetail) result.getBody();
            assertThat(body.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
            assertThat(body.getTitle()).isEqualTo("Optimistic lock failure");
            assertThat(body.getDetail()).contains("modified by a concurrent request");
        }
    }

    /**
     * A unique-constraint violation reaching the catch-all answered {@code 500},
     * which tells a caller to retry a request that can never succeed. These pin
     * the status and that the schema stays out of the body.
     */
    @Nested
    class HandleDuplicateKeyExceptionTests {

        /** The message a driver puts on the violation, schema names and all. */
        private static final String DUPLICATE_SQL = "could not execute statement; SQL [insert into tag]; "
            + "duplicate key value violates unique constraint \"tag_name_key\"";

        @Test
        void shouldReturnConflictProblemWhenDuplicateKeyExceptionHandled() {

            // Arrange
            final DuplicateKeyException exception = new DuplicateKeyException(DUPLICATE_SQL);

            // Act
            final ResponseEntity<Object> result = handler.handleDuplicateKeyException(exception, webRequest);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(result.getBody()).isInstanceOf(ProblemDetail.class);
            final ProblemDetail body = (ProblemDetail) result.getBody();
            assertThat(body.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
            assertThat(body.getTitle()).isEqualTo(SafeMessage.DUPLICATE_KEY_TITLE);
        }

        @Test
        void shouldKeepTheSchemaOutOfTheBody() {

            // Arrange
            final DuplicateKeyException exception = new DuplicateKeyException(DUPLICATE_SQL);

            // Act
            final ResponseEntity<Object> result = handler.handleDuplicateKeyException(exception, webRequest);

            // Assert
            assertThat(((ProblemDetail) result.getBody()).getDetail())
                .as("a caller must not learn the constraint or the value that collided")
                .isEqualTo(SafeMessage.DUPLICATE_KEY)
                .doesNotContain("tag_name_key")
                .doesNotContain("insert into");
        }
    }

    /**
     * Verifies that a write the store refused for a missing, repeated or disallowed value or a
     * broken reference answers a client error with nothing of the schema in the body, and that
     * any other integrity failure stays a server error.
     */
    @Nested
    class HandleDataIntegrityViolationExceptionTests {

        /** The SQLSTATE of a not-null violation. */
        private static final String NOT_NULL_STATE = "23502";

        /** The message a driver puts on a violation, column name and all. */
        private static final String NOT_NULL_SQL = "null value in column \"reference\" of relation \"orders\"";

        /** The message a persistence layer wraps an untranslated refusal in. */
        private static final String BATCH_FAILURE = "could not execute batch";

        @Test
        void shouldReturnBadRequestProblemWhenStoreReportsMissingValue() {

            // Arrange
            final DataIntegrityViolationException exception
                = new DataIntegrityViolationException(NOT_NULL_SQL, new SQLException(NOT_NULL_SQL, NOT_NULL_STATE));

            // Act
            final ResponseEntity<Object> result = handler.handleDataIntegrityViolationException(exception, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            final ProblemDetail body = (ProblemDetail) result.getBody();
            assertThat(body.getTitle()).isEqualTo(SafeMessage.MISSING_VALUE_TITLE);
            assertThat(body.getDetail()).as("a caller must not learn the column the store refused")
                .isEqualTo(SafeMessage.MISSING_VALUE)
                .doesNotContain("reference");
        }

        @Test
        void shouldReturnBadRequestProblemWhenUntranslatedRefusalReachesCatchAll() {

            // Arrange
            final IllegalStateException untranslated
                = new IllegalStateException(BATCH_FAILURE, new SQLException(NOT_NULL_SQL, NOT_NULL_STATE));

            // Act
            final ResponseEntity<Object> result = handler.handleUnexpectedException(untranslated, webRequest);

            // Assert
            assertThat(result.getStatusCode()).as("a refused write the persistence layer did not translate")
                .isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void shouldReturnConflictProblemWhenStoreReportsRepeatedUniqueValue() {

            // Arrange
            final DataIntegrityViolationException exception
                = new DataIntegrityViolationException(NOT_NULL_SQL, new SQLException(NOT_NULL_SQL, "23505"));

            // Act
            final ResponseEntity<Object> result = handler.handleDataIntegrityViolationException(exception, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        }

        @Test
        void shouldReturnConflictProblemWhenStoreReportsBrokenReference() {

            // Arrange
            final DataIntegrityViolationException exception
                = new DataIntegrityViolationException(NOT_NULL_SQL, new SQLException(NOT_NULL_SQL, "23503"));

            // Act
            final ResponseEntity<Object> result = handler.handleDataIntegrityViolationException(exception, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(((ProblemDetail) result.getBody()).getTitle()).isEqualTo(SafeMessage.BROKEN_REFERENCE_TITLE);
        }

        @Test
        void shouldReturnBadRequestProblemWhenUntranslatedDisallowedValueReachesCatchAll() {

            // Arrange
            final IllegalStateException untranslated
                = new IllegalStateException(BATCH_FAILURE, new SQLException(NOT_NULL_SQL, "23514"));

            // Act
            final ResponseEntity<Object> result = handler.handleUnexpectedException(untranslated, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(((ProblemDetail) result.getBody()).getDetail()).isEqualTo(SafeMessage.DISALLOWED_VALUE);
        }

        @Test
        void shouldReturnInternalServerErrorWhenIntegrityFailureIsUnclassified() {

            // Arrange
            final DataIntegrityViolationException exception
                = new DataIntegrityViolationException(NOT_NULL_SQL, new SQLException(NOT_NULL_SQL, "23P01"));

            // Act
            final ResponseEntity<Object> result = handler.handleDataIntegrityViolationException(exception, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Verifies that a failed outbound HTTP call answers {@code 502} with nothing of the
     * downstream answer in the body.
     */
    @Nested
    class HandleUpstreamFailureTests {

        /** The downstream answer a call failure carries, which must never reach the caller. */
        private static final String DOWNSTREAM_ANSWER = "billing answered 500 at http://billing.internal/invoices";

        @Test
        void shouldReturnBadGatewayWhenOutboundCallFailed() {

            // Arrange
            final IllegalStateException wrapped
                = new IllegalStateException("adapter failed", new HttpClientException(DOWNSTREAM_ANSWER));

            // Act
            final ResponseEntity<Object> result = handler.handleUnexpectedException(wrapped, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
        }

        @Test
        void shouldKeepTheDownstreamAnswerOutOfTheBody() {

            // Act
            final ResponseEntity<Object> result
                = handler.handleUnexpectedException(new HttpClientException(DOWNSTREAM_ANSWER), webRequest);

            // Assert
            assertThat(((ProblemDetail) result.getBody()).getDetail()).isEqualTo(SafeMessage.UPSTREAM_FAILURE);
        }
    }

    /**
     * Verifies that a missing tenant answers {@code 400 tenant_required} even when the transaction manager that
     * opened the session reports it wrapped.
     */
    @Nested
    class HandleMissingTenantTests {

        @Test
        void shouldAnswerBadRequestWhenTransactionBeginFailedForMissingTenant() {

            // Arrange
            final CannotCreateTransactionException wrapped = new CannotCreateTransactionException(
                "Could not open JPA EntityManager for transaction", new TenantRequiredException());

            // Act
            final ResponseEntity<Object> result = handler.handleUnexpectedException(wrapped, webRequest);

            // Assert
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(((ProblemDetail) result.getBody()).getTitle())
                .isEqualTo(TenantRequiredException.TENANT_REQUIRED_CODE);
        }
    }
}
