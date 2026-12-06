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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.TransientDataAccessException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RetryableExceptions}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RetryableExceptionsTest {

    /** The deadlock category token. */
    private static final String DEADLOCK = "deadlock";

    /** The connection category token. */
    private static final String CONNECTION = "connection";

    @Test
    void shouldMapDeadlockToConcurrencyFailure() {

        assertThat(RetryableExceptions.resolve(List.of(DEADLOCK))).containsExactly(ConcurrencyFailureException.class);
    }

    @Test
    void shouldMapConnectionToTransientDataAccess() {

        assertThat(RetryableExceptions.resolve(List.of(CONNECTION)))
            .containsExactly(TransientDataAccessException.class);
    }

    @Test
    void shouldMapBothCategoriesWithoutDuplicates() {

        assertThat(RetryableExceptions.resolve(List.of(DEADLOCK, "lock", CONNECTION, "transient")))
            .containsExactly(ConcurrencyFailureException.class, TransientDataAccessException.class);
    }

    @Test
    void shouldIgnoreUnknownCategory() {

        assertThat(RetryableExceptions.resolve(List.of("mystery"))).isEmpty();
    }
}
