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

import io.r2dbc.spi.R2dbcException;
import org.jspecify.annotations.Nullable;

/**
 * Reads the SQLSTATE an R2DBC failure reports.
 *
 * <p>
 * Kept apart from {@link StoreSqlStates} so the R2DBC type is resolved only
 * once the R2DBC API is known to be on the classpath: the API is optional, and
 * an application without it must never load this class.
 * </p>
 *
 * {@snippet :
 *
 * String state = R2dbcSqlState.of(cause); // "23502" for an R2DBC not-null failure
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcSqlState {

    private R2dbcSqlState() {

        // Not instantiable
    }

    /**
     * Returns the SQLSTATE a cause reports when it is an R2DBC failure.
     *
     * @param  cause one link of a failure's cause chain.
     * @return       its SQLSTATE, or {@code null} when it is not an R2DBC
     *               failure or reports none.
     */
    static @Nullable String of(final Throwable cause) {

        if (cause instanceof final R2dbcException r2dbc) {

            return r2dbc.getSqlState();
        }
        return null;
    }
}
