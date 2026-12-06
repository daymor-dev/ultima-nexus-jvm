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

import java.sql.SQLException;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link IntegrityViolation}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class IntegrityViolationTest {

    /** SQLSTATE of a not-null violation. */
    private static final String NOT_NULL = "23502";

    /** SQLSTATE of a unique violation. */
    private static final String UNIQUE = "23505";

    /** SQLSTATE of a foreign-key violation. */
    private static final String FOREIGN_KEY = "23503";

    /** SQLSTATE of a check violation. */
    private static final String CHECK = "23514";

    /** SQLSTATE of an exclusion violation, which is not classified. */
    private static final String EXCLUSION = "23P01";

    @Test
    void shouldClassifyMissingValueWhenWrappedSqlStateIsNotNullViolation() {

        final RuntimeException failure = wrapped(new SQLException("null value", NOT_NULL));

        assertThat(IntegrityViolation.of(failure)).contains(IntegrityViolation.MISSING_VALUE);
    }

    @Test
    void shouldClassifyDuplicateValueWhenWrappedSqlStateIsUniqueViolation() {

        final RuntimeException failure = wrapped(new SQLException("duplicate key", UNIQUE));

        assertThat(IntegrityViolation.of(failure)).contains(IntegrityViolation.DUPLICATE_VALUE);
    }

    @Test
    void shouldClassifyBrokenReferenceWhenWrappedSqlStateIsForeignKeyViolation() {

        final RuntimeException failure = wrapped(new SQLException("foreign key", FOREIGN_KEY));

        assertThat(IntegrityViolation.of(failure)).contains(IntegrityViolation.BROKEN_REFERENCE);
    }

    @Test
    void shouldClassifyBrokenReferenceWhenWrappedSqlStateIsRestrictViolation() {

        final RuntimeException failure = wrapped(new SQLException("restrict", "23001"));

        assertThat(IntegrityViolation.of(failure)).as("a RESTRICT foreign key reports restrict_violation, not 23503")
            .contains(IntegrityViolation.BROKEN_REFERENCE);
    }

    @Test
    void shouldClassifyDisallowedValueWhenWrappedSqlStateIsCheckViolation() {

        final RuntimeException failure = wrapped(new SQLException("check constraint", CHECK));

        assertThat(IntegrityViolation.of(failure)).contains(IntegrityViolation.DISALLOWED_VALUE);
    }

    @Test
    void shouldReadCheckViolationThroughSuppliedReaderWhenDriverIsNotJdbc() {

        final RuntimeException driverFailure = new IllegalArgumentException(CHECK);

        assertThat(IntegrityViolation.of(wrapped(driverFailure), IntegrityViolationTest::driverSqlState))
            .contains(IntegrityViolation.DISALLOWED_VALUE);
    }

    @Test
    void shouldClassifyNothingWhenSqlStateIsAnotherConstraint() {

        final RuntimeException failure = wrapped(new SQLException("exclusion", EXCLUSION));

        assertThat(IntegrityViolation.of(failure)).isEmpty();
    }

    @Test
    void shouldClassifyNothingWhenNoCauseCarriesSqlState() {

        assertThat(IntegrityViolation.of(new IllegalStateException("not a store failure"))).isEmpty();
    }

    @Test
    void shouldReadSqlStateThroughSuppliedReaderWhenDriverIsNotJdbc() {

        final RuntimeException driverFailure = new IllegalArgumentException(NOT_NULL);

        assertThat(IntegrityViolation.of(wrapped(driverFailure), IntegrityViolationTest::driverSqlState))
            .contains(IntegrityViolation.MISSING_VALUE);
    }

    @Test
    void shouldStopWalkingWhenCauseChainLoops() {

        final RuntimeException failure = new IllegalStateException("outer");
        final RuntimeException inner = new IllegalStateException("inner");
        failure.initCause(inner);
        inner.initCause(failure);

        assertThat(IntegrityViolation.of(failure)).isEmpty();
    }

    private static @Nullable String driverSqlState(final Throwable cause) {

        if (cause instanceof IllegalArgumentException) {

            return cause.getMessage();
        }
        return null;
    }

    private static RuntimeException wrapped(final Exception cause) {

        return new IllegalStateException("could not execute statement", new IllegalStateException(cause));
    }
}
