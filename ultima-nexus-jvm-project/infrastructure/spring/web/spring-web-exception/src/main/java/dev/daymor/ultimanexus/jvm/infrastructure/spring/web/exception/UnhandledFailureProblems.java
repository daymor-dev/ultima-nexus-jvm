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
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.IntegrityViolation;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Classifies a failure no dedicated handler answered, before it becomes a
 * generic {@code 500}.
 *
 * <p>
 * Two kinds of failure reach the catch-all without being a server fault: a
 * write the store refused on an integrity constraint, which is a statement
 * about the request, and a downstream HTTP service that failed, which is a
 * {@code 502}. The store refusal is consulted first: it is the database's own
 * answer, while a downstream failure may merely have preceded it.
 * </p>
 *
 * {@snippet :
 *
 * ProblemDetail problem = UnhandledFailureProblems.classify(failure).orElse(null);
 * }
 *
 * @author Malcolm Rozé
 * @see    IntegrityViolationProblems
 * @see    UpstreamFailureProblems
 * @since  0.9.0
 */
public final class UnhandledFailureProblems {

    private UnhandledFailureProblems() {

        // Not instantiable
    }

    /**
     * Finds the framework refusal a piece of infrastructure reported wrapped in its own exception: a missing tenant,
     * which Hibernate raises as a tenant-scoped session opens and a transaction manager beginning a transaction
     * wraps.
     *
     * <p>
     * Consulted first: the refusal is the caller's mistake and is answered exactly as if it had been thrown bare.
     * </p>
     *
     * {@snippet :
     *
     * UnhandledFailureProblems.wrappedRefusal(failure).ifPresent(refusal -> answer(refusal));
     * }
     *
     * @param  failure the failure no dedicated handler answered.
     * @return         the refusal along its cause chain, or empty when the failure has another reason.
     */
    public static Optional<BaseException> wrappedRefusal(final Throwable failure) {

        return TenantRequiredException.foundIn(failure).map(BaseException.class::cast);
    }

    /**
     * Answers a failure whose class declares its own answer with {@code @ErrorMapping}.
     *
     * <p>
     * Consulted before {@link #classify(Throwable)}: a mapping is the application's deliberate answer, so it is neither
     * logged as a server fault nor second-guessed by the store and upstream classification.
     * </p>
     *
     * {@snippet :
     *
     * Optional<ProblemDetail> problem = UnhandledFailureProblems.mapped(failure);
     * }
     *
     * @param  failure the failure no dedicated handler answered.
     * @return         the mapped problem, or empty when the class declares none.
     */
    public static Optional<ProblemDetail> mapped(final Throwable failure) {

        return MappedErrorProblems.classify(failure);
    }

    /**
     * Classifies a failure raised on the servlet stack, reading a store
     * refusal's SQLSTATE through JDBC.
     *
     * {@snippet :
     *
     * Optional<ProblemDetail> problem = UnhandledFailureProblems.classify(failure);
     * }
     *
     * @param  failure the failure no dedicated handler answered.
     * @return         the problem to answer, or empty when it is a server
     *                 fault.
     */
    public static Optional<ProblemDetail> classify(final Throwable failure) {

        return classify(failure, IntegrityViolation::jdbcSqlState);
    }

    /**
     * Classifies a failure, reading a store refusal's SQLSTATE through
     * {@code sqlStateOf}, so a driver API other than JDBC can supply it.
     *
     * {@snippet :
     *
     * Optional<ProblemDetail> problem = UnhandledFailureProblems.classify(failure, StoreSqlStates::of);
     * }
     *
     * @param  failure    the failure no dedicated handler answered.
     * @param  sqlStateOf returns a cause's SQLSTATE, or {@code null} when that
     *                    cause carries none.
     * @return            the problem to answer, or empty when it is a server
     *                    fault.
     */
    public static Optional<ProblemDetail> classify(
        final Throwable failure, final Function<Throwable, @Nullable String> sqlStateOf) {

        return IntegrityViolationProblems.classify(failure, sqlStateOf)
            .or(() -> MissingStoredObjectProblems.classify(failure))
            .or(() -> UpstreamFailureProblems.classify(failure));
    }
}
