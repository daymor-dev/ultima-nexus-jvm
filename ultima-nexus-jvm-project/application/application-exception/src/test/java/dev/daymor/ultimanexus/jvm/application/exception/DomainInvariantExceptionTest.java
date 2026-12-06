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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DomainInvariantException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DomainInvariantExceptionTest {

    /** The domain_invariant error code. */
    private static final String DOMAIN_INVARIANT_CODE = "domain_invariant";

    /** Error message used for testing. */
    private static final String MESSAGE = "price must not be negative";

    @Nested
    class ConstructorWithMessageTests {

        @Test
        void shouldSetCodeAndMessageWhenCreatedWithMessage() {

            final DomainInvariantException exception = new DomainInvariantException(MESSAGE);

            assertThat(exception.getCode()).isEqualTo(DOMAIN_INVARIANT_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class ConstructorWithMessageAndCauseTests {

        @Test
        void shouldSetCauseWhenCreatedWithMessageAndCause() {

            final Throwable cause = new IllegalArgumentException("price = -1");

            final DomainInvariantException exception = new DomainInvariantException(MESSAGE, cause);

            assertThat(exception.getCode()).isEqualTo(DOMAIN_INVARIANT_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isSameAs(cause);
        }
    }
}
