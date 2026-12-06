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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception;

import java.sql.SQLException;

import io.r2dbc.spi.R2dbcDataIntegrityViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link ReactiveControllerExceptionHandler} answers a
 * write the store refused.
 *
 * <p>
 * Each refusal is a statement about the request — a missing value, a
 * duplicate, a broken reference, a value outside a check — so it answers a
 * client status with a message that names none of the schema, whether Spring
 * translated the failure or it reached the catch-all untranslated, and
 * whichever driver API (R2DBC or JDBC) carried the SQLSTATE.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveStoreRefusalMappingTest {

    /** The message a driver puts on a unique-constraint violation, schema names and all. */
    private static final String DUPLICATE_SQL = "executeMany; SQL [INSERT INTO \"tag\" (\"id\", \"name\")]; "
        + "duplicate key value violates unique constraint \"tag_name_key\"";

    /** The message a driver puts on a not-null violation, column name and all. */
    private static final String NOT_NULL_SQL = "null value in column \"reference\" violates not-null constraint";

    /** The SQLSTATE of a not-null violation. */
    private static final String NOT_NULL_STATE = "23502";

    /** The message a persistence layer wraps an untranslated refusal in. */
    private static final String STATEMENT_FAILURE = "could not execute statement";

    /** The handler under test. */
    private final ReactiveControllerExceptionHandler handler = new ReactiveControllerExceptionHandler(
        new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS)));

    @Test
    void shouldMapTheDuplicateKeyToConflict() {

        // A unique-constraint violation is a statement about the request, not a server fault:
        // unhandled it answered 500, which tells the caller to retry what can never succeed.
        final ResponseEntity<Object> response
            = handler.handleDuplicateKeyException(new DuplicateKeyException(DUPLICATE_SQL));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void shouldKeepTheSchemaOutOfTheDuplicateKeyBody() {

        final ResponseEntity<Object> response
            = handler.handleDuplicateKeyException(new DuplicateKeyException(DUPLICATE_SQL));

        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("a caller must not learn the constraint or the value that collided")
            .isEqualTo(SafeMessage.DUPLICATE_KEY)
            .doesNotContain("tag_name_key")
            .doesNotContain("INSERT");
    }

    @Test
    void shouldMapAnR2dbcNotNullViolationToBadRequest() {

        final DataIntegrityViolationException exception = new DataIntegrityViolationException(NOT_NULL_SQL,
            new R2dbcDataIntegrityViolationException(NOT_NULL_SQL, NOT_NULL_STATE));

        final ResponseEntity<Object> response = handler.handleDataIntegrityViolationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("a caller must not learn the column the store refused")
            .isEqualTo(SafeMessage.MISSING_VALUE)
            .doesNotContain("reference");
    }

    @Test
    void shouldMapUntranslatedNotNullViolationToBadRequestWhenCatchAllReceivesIt() {

        final IllegalStateException untranslated
            = new IllegalStateException(STATEMENT_FAILURE, new SQLException(NOT_NULL_SQL, NOT_NULL_STATE));

        final ResponseEntity<Object> response = handler.handleUnexpectedException(untranslated);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldMapJdbcNotNullViolationToBadRequest() {

        final DataIntegrityViolationException exception
            = new DataIntegrityViolationException(NOT_NULL_SQL, new SQLException(NOT_NULL_SQL, NOT_NULL_STATE));

        final ResponseEntity<Object> response = handler.handleDataIntegrityViolationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void shouldMapAnR2dbcForeignKeyViolationToConflict() {

        final DataIntegrityViolationException exception = new DataIntegrityViolationException(NOT_NULL_SQL,
            new R2dbcDataIntegrityViolationException(NOT_NULL_SQL, "23503"));

        final ResponseEntity<Object> response = handler.handleDataIntegrityViolationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(((ProblemDetail) response.getBody()).getDetail()).isEqualTo(SafeMessage.BROKEN_REFERENCE);
    }

    @Test
    void shouldMapUntranslatedR2dbcCheckViolationToBadRequestWhenCatchAllReceivesIt() {

        final IllegalStateException untranslated = new IllegalStateException(STATEMENT_FAILURE,
            new R2dbcDataIntegrityViolationException(NOT_NULL_SQL, "23514"));

        final ResponseEntity<Object> response = handler.handleUnexpectedException(untranslated);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((ProblemDetail) response.getBody()).getDetail()).isEqualTo(SafeMessage.DISALLOWED_VALUE);
    }

    @Test
    void shouldKeepUnclassifiedIntegrityFailureAsServerError() {

        final DataIntegrityViolationException exception = new DataIntegrityViolationException(NOT_NULL_SQL,
            new R2dbcDataIntegrityViolationException(NOT_NULL_SQL, "23P01"));

        final ResponseEntity<Object> response = handler.handleDataIntegrityViolationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }
}
