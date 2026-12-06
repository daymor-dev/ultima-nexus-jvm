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
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * The integrity constraints a store can refuse a write for, classified by
 * their standard SQLSTATE.
 *
 * <p>
 * A refused write surfaces as whatever exception the store's driver and its
 * framework integration wrap it in, so the transports cannot map it by type.
 * The SQLSTATE the database reported travels in the cause chain, and its
 * meaning is fixed by the SQL standard across databases: {@code 23502} is a
 * missing value for a column that takes none, {@code 23503} a reference to a
 * row that does not exist or the removal of a row others still reference,
 * {@code 23505} a value a unique constraint already holds, {@code 23514} a
 * value a check constraint does not allow. Every transport classifies a failure through here
 * and answers with a client error — the request, not the server, is what
 * broke the constraint — without echoing the constraint, the column or the SQL.
 * </p>
 *
 * {@snippet :
 * Optional<IntegrityViolation> violation = IntegrityViolation.of(failure);
 *
 * if (violation.orElse(null) == IntegrityViolation.MISSING_VALUE) {
 *
 *     return badRequest(SafeMessage.MISSING_VALUE);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum IntegrityViolation {

    /** A write left out a value the column cannot be stored without ({@code 23502}). */
    MISSING_VALUE("23502"),

    /**
     * A write referenced a row that does not exist, or removed a row other
     * rows still reference: {@code 23503} for a foreign key that takes no
     * action, {@code 23001} for one declared {@code RESTRICT} — the rule the
     * generated migrations give a required reference.
     */
    BROKEN_REFERENCE("23503", "23001"),

    /** A write repeated a value a unique constraint already holds ({@code 23505}). */
    DUPLICATE_VALUE("23505"),

    /** A write carried a value a check constraint does not allow ({@code 23514}). */
    DISALLOWED_VALUE("23514");

    /** Deepest cause chain walked, so a self-referencing chain cannot loop forever. */
    private static final int MAX_CAUSE_DEPTH = 32;

    /** The standard SQLSTATEs the database reports for this violation. */
    private final Set<String> sqlStates;

    IntegrityViolation(final String... states) {

        this.sqlStates = Set.of(states);
    }

    /**
     * Classifies a failure raised through JDBC.
     *
     * @param  failure the failure a write raised.
     * @return         the violated constraint, or empty when the failure is
     *                 not one of these integrity violations.
     */
    public static Optional<IntegrityViolation> of(final Throwable failure) {

        return of(failure, IntegrityViolation::jdbcSqlState);
    }

    /**
     * Classifies a failure, reading each cause's SQLSTATE through
     * {@code sqlStateOf}, so a driver API other than JDBC can supply it.
     *
     * <p>
     * The first cause that reports a SQLSTATE decides: it is the database's
     * own answer, and the causes wrapped around it only restate it.
     * </p>
     *
     * @param  failure    the failure a write raised.
     * @param  sqlStateOf returns a cause's SQLSTATE, or {@code null} when that
     *                    cause carries none.
     * @return            the violated constraint, or empty when the failure is
     *                    not one of these integrity violations.
     */
    public static Optional<IntegrityViolation> of(
        final Throwable failure, final Function<Throwable, @Nullable String> sqlStateOf) {

        Throwable cause = failure;

        for (int depth = 0; cause != null && depth < MAX_CAUSE_DEPTH; depth++) {

            final String state = sqlStateOf.apply(cause);

            if (state != null) {

                return fromSqlState(state);
            }
            cause = cause.getCause();
        }
        return Optional.empty();
    }

    /**
     * Returns the SQLSTATE a JDBC failure carries.
     *
     * @param  cause one link of a failure's cause chain.
     * @return       its SQLSTATE, or {@code null} when it is not a JDBC
     *               failure or reports none.
     */
    public static @Nullable String jdbcSqlState(final Throwable cause) {

        if (cause instanceof final SQLException sqlException) {

            return sqlException.getSQLState();
        }
        return null;
    }

    private static Optional<IntegrityViolation> fromSqlState(final String state) {

        for (final IntegrityViolation violation: values()) {

            if (violation.sqlStates.contains(state)) {

                return Optional.of(violation);
            }
        }
        return Optional.empty();
    }
}
