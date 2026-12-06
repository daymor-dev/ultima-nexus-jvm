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

import java.util.Optional;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.exception.IntegrityViolation;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;

/**
 * Builds the RFC 9457 problem detail a web stack answers a store's integrity
 * refusal with.
 *
 * <p>
 * Shared by the servlet and the reactive exception handlers, so a refused
 * write answers the same on both: a missing value and a value a check
 * constraint does not allow are {@code 400 Bad Request}, a repeated unique
 * value and a broken reference between records {@code 409 Conflict}. The body carries only the
 * framework's safe wording — never the column, the constraint or the SQL.
 * </p>
 *
 * {@snippet :
 * IntegrityViolationProblems.classify(failure).ifPresent(problem -> respond(problem.getStatus(), problem));
 * }
 *
 * @author Malcolm Rozé
 * @see    IntegrityViolation
 * @since  0.9.0
 */
public final class IntegrityViolationProblems {

    private IntegrityViolationProblems() {

        // Not instantiable
    }

    /**
     * Classifies a failure raised through JDBC and returns the problem detail
     * answering it.
     *
     * {@snippet :
     *
     * ProblemDetail problem = IntegrityViolationProblems.classify(failure).orElse(null); // 400 for a 23502
     * }
     *
     * @param  failure the failure a write raised.
     * @return         the problem detail, or empty when the failure is not a
     *                 classified integrity violation.
     */
    public static Optional<ProblemDetail> classify(final Throwable failure) {

        return IntegrityViolation.of(failure).map(IntegrityViolationProblems::problemFor);
    }

    /**
     * Classifies a failure, reading each cause's SQLSTATE through
     * {@code sqlStateOf}, and returns the problem detail answering it.
     *
     * {@snippet :
     *
     * ProblemDetail problem = IntegrityViolationProblems
     *     .classify(failure, cause -> cause instanceof R2dbcException r2dbc ? r2dbc.getSqlState() : null)
     *     .orElse(null);
     * }
     *
     * @param  failure    the failure a write raised.
     * @param  sqlStateOf returns a cause's SQLSTATE, or {@code null} when that
     *                    cause carries none.
     * @return            the problem detail, or empty when the failure is not
     *                    a classified integrity violation.
     */
    public static Optional<ProblemDetail> classify(
        final Throwable failure, final Function<Throwable, @Nullable String> sqlStateOf) {

        return IntegrityViolation.of(failure, sqlStateOf).map(IntegrityViolationProblems::problemFor);
    }

    /**
     * Returns the problem detail answering {@code violation}.
     *
     * @param  violation the constraint the store reported as violated.
     * @return           the problem detail, its status set.
     */
    private static ProblemDetail problemFor(final IntegrityViolation violation) {

        return switch (violation) {

            case MISSING_VALUE
                -> problem(HttpStatus.BAD_REQUEST, SafeMessage.MISSING_VALUE, SafeMessage.MISSING_VALUE_TITLE);
            case BROKEN_REFERENCE
                -> problem(HttpStatus.CONFLICT, SafeMessage.BROKEN_REFERENCE, SafeMessage.BROKEN_REFERENCE_TITLE);
            case DUPLICATE_VALUE
                -> problem(HttpStatus.CONFLICT, SafeMessage.DUPLICATE_KEY, SafeMessage.DUPLICATE_KEY_TITLE);
            case DISALLOWED_VALUE
                -> problem(HttpStatus.BAD_REQUEST, SafeMessage.DISALLOWED_VALUE, SafeMessage.DISALLOWED_VALUE_TITLE);
        };
    }

    private static ProblemDetail problem(final HttpStatus status, final String detail, final String title) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
