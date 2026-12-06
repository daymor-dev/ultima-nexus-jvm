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

import java.sql.SQLException;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link IntegrityViolationProblems}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IntegrityViolationProblemsTest {

    /** SQLSTATE of a not-null violation. */
    private static final String NOT_NULL = "23502";

    /** SQLSTATE of a unique violation. */
    private static final String UNIQUE = "23505";

    /** SQLSTATE of a foreign-key violation. */
    private static final String FOREIGN_KEY = "23503";

    /** SQLSTATE of a check violation. */
    private static final String CHECK = "23514";

    /** The table the driver messages name, which must never reach the body. */
    private static final String TABLE = "orders";

    /** The message a persistence layer wraps a refused statement in. */
    private static final String STATEMENT_FAILURE = "could not execute statement";

    /** The message a driver puts on a foreign-key violation, schema names and all. */
    private static final String FOREIGN_KEY_SQL
        = "insert or update on table \"orders\" violates foreign key constraint \"orders_customer_id_fkey\"";

    /** The message a driver puts on a check violation, schema names and all. */
    private static final String CHECK_SQL
        = "new row for relation \"orders\" violates check constraint \"orders_quantity_check\"";

    @Test
    void shouldAnswerBadRequestWhenJdbcReportsMissingValue() {

        final RuntimeException failure = new IllegalStateException(new SQLException("null value", NOT_NULL));

        final ProblemDetail problem = IntegrityViolationProblems.classify(failure).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.MISSING_VALUE_TITLE);
    }

    @Test
    void shouldAnswerConflictWhenSuppliedReaderReportsDuplicateValue() {

        final RuntimeException failure = new IllegalStateException(new IllegalArgumentException(UNIQUE));

        final ProblemDetail problem
            = IntegrityViolationProblems.classify(failure, IntegrityViolationProblemsTest::driverSqlState)
                .orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.DUPLICATE_KEY_TITLE);
    }

    @Test
    void shouldAnswerConflictWhenJdbcReportsBrokenReferenceDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(FOREIGN_KEY_SQL, FOREIGN_KEY)));

        final ProblemDetail problem = IntegrityViolationProblems.classify(failure).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.BROKEN_REFERENCE_TITLE);
        assertThat(problem.getDetail()).as("a caller must not learn the table or the constraint")
            .isEqualTo(SafeMessage.BROKEN_REFERENCE)
            .doesNotContain(TABLE)
            .doesNotContain("fkey");
    }

    @Test
    void shouldAnswerBadRequestWhenJdbcReportsDisallowedValueDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(CHECK_SQL, CHECK)));

        final ProblemDetail problem = IntegrityViolationProblems.classify(failure).orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.DISALLOWED_VALUE_TITLE);
        assertThat(problem.getDetail()).as("a caller must not learn the table or the rule")
            .isEqualTo(SafeMessage.DISALLOWED_VALUE)
            .doesNotContain(TABLE)
            .doesNotContain("quantity");
    }

    @Test
    void shouldAnswerConflictWhenSuppliedReaderReportsBrokenReference() {

        final RuntimeException failure = new IllegalStateException(new IllegalArgumentException(FOREIGN_KEY));

        final ProblemDetail problem
            = IntegrityViolationProblems.classify(failure, IntegrityViolationProblemsTest::driverSqlState)
                .orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
    }

    @Test
    void shouldAnswerBadRequestWhenSuppliedReaderReportsDisallowedValue() {

        final RuntimeException failure = new IllegalStateException(new IllegalArgumentException(CHECK));

        final ProblemDetail problem
            = IntegrityViolationProblems.classify(failure, IntegrityViolationProblemsTest::driverSqlState)
                .orElseThrow();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void shouldClassifyNothingWhenNoCauseCarriesSqlState() {

        assertThat(IntegrityViolationProblems.classify(new IllegalStateException("not a store failure"))).isEmpty();
    }

    private static @Nullable String driverSqlState(final Throwable cause) {

        if (cause instanceof IllegalArgumentException) {

            return cause.getMessage();
        }
        return null;
    }
}
