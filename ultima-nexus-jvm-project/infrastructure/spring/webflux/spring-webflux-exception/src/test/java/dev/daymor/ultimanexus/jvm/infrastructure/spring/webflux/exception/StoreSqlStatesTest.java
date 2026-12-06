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

import dev.daymor.ultimanexus.jvm.application.exception.IntegrityViolation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link StoreSqlStates}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StoreSqlStatesTest {

    /** The message the drivers put on the refusals under test. */
    private static final String REFUSED = "duplicate key value violates unique constraint";

    @Test
    void shouldClassifyAnR2dbcRefusalNestedInTheCauseChain() {

        final DataIntegrityViolationException failure = new DataIntegrityViolationException(REFUSED,
            new IllegalStateException(REFUSED, new R2dbcDataIntegrityViolationException(REFUSED, "23505")));

        assertThat(StoreSqlStates.violation(failure)).contains(IntegrityViolation.DUPLICATE_VALUE);
    }

    @Test
    void shouldClassifyJdbcRefusalWhenReachedFromReactiveHandler() {

        final DataIntegrityViolationException failure
            = new DataIntegrityViolationException(REFUSED, new SQLException(REFUSED, "23503"));

        assertThat(StoreSqlStates.violation(failure)).contains(IntegrityViolation.BROKEN_REFERENCE);
    }

    @Test
    void shouldReturnEmptyWhenTheFailureIsNoIntegrityViolation() {

        assertThat(StoreSqlStates.violation(new IllegalStateException(REFUSED))).isEmpty();
    }
}
