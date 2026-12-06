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

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.exception.IntegrityViolation;

/**
 * Reads the SQLSTATE a reactive store's failure carries, from either driver
 * API.
 *
 * <p>
 * A reactive application stores through R2DBC, whose failures report their
 * SQLSTATE through {@code io.r2dbc.spi.R2dbcException} rather than
 * JDBC's {@code SQLException}; a blocking store reached from a reactive
 * handler still reports it through JDBC. Both are read, so a refused write
 * classifies the same whichever driver refused it.
 * </p>
 *
 * {@snippet :
 *
 * Optional<ProblemDetail> problem = IntegrityViolationProblems.classify(failure, StoreSqlStates::of);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StoreSqlStates {

    /**
     * Whether the R2DBC API is on the classpath. {@link R2dbcSqlState} is only
     * reached when it is, so an application without R2DBC never loads that
     * class nor the R2DBC type it resolves.
     */
    private static final boolean R2DBC_PRESENT
        = ClassUtils.isPresent("io.r2dbc.spi.R2dbcException", ClassUtils.getDefaultClassLoader());

    private StoreSqlStates() {

        // Not instantiable
    }

    /**
     * Classifies a failed write by the integrity constraint the store refused
     * it on, reading the SQLSTATE from whichever driver API reported it.
     *
     * {@snippet :
     *
     * boolean taken = StoreSqlStates.violation(failure).filter(IntegrityViolation.DUPLICATE_VALUE::equals).isPresent();
     * }
     *
     * @param  failure the failure the write raised.
     * @return         the violated constraint, or empty when the failure is
     *                 not an integrity violation.
     */
    public static Optional<IntegrityViolation> violation(final Throwable failure) {

        return IntegrityViolation.of(failure, StoreSqlStates::of);
    }

    /**
     * Returns the SQLSTATE one link of a failure's cause chain reports.
     *
     * {@snippet :
     *
     * Optional<ProblemDetail> problem = IntegrityViolationProblems.classify(failure, StoreSqlStates::of);
     * }
     *
     * @param  cause the cause to read.
     * @return       its SQLSTATE, or {@code null} when it reports none.
     */
    public static @Nullable String of(final Throwable cause) {

        final String jdbcState = IntegrityViolation.jdbcSqlState(cause);

        if (jdbcState != null || !R2DBC_PRESENT) {

            return jdbcState;
        }
        // Guarded by R2DBC_PRESENT: loading R2dbcSqlState resolves the optional R2DBC type.
        return R2dbcSqlState.of(cause);
    }
}
