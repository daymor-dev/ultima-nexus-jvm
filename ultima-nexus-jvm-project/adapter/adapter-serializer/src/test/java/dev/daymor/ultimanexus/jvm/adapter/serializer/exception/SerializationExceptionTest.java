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

package dev.daymor.ultimanexus.jvm.adapter.serializer.exception;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SerializationException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SerializationExceptionTest {

    /** Error code expected for all serialization exceptions. */
    private static final String EXPECTED_CODE = "serialization_error";

    /** Message used in single-arg constructor tests. */
    private static final String ERROR_MESSAGE = "Failed to serialize";

    /** Message used in two-arg constructor tests. */
    private static final String CAUSE_MESSAGE = "Cause of failure";

    /** Root cause message. */
    private static final String ROOT_CAUSE_MESSAGE = "root cause";

    @Nested
    class SingleArgConstructorTests {

        @Test
        void shouldSetErrorCodeWhenMessageProvided() {

            // Act
            final SerializationException exception = new SerializationException(ERROR_MESSAGE);

            // Assert
            assertThat(exception.getCode()).isEqualTo(EXPECTED_CODE);
        }

        @Test
        void shouldPreserveMessageWhenMessageProvided() {

            // Act
            final SerializationException exception = new SerializationException(ERROR_MESSAGE);

            // Assert
            assertThat(exception.getMessage()).isEqualTo(ERROR_MESSAGE);
        }

        @Test
        void shouldHaveNullCauseWhenSingleArgUsed() {

            // Act
            final SerializationException exception = new SerializationException(ERROR_MESSAGE);

            // Assert
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class TwoArgConstructorTests {

        @Test
        void shouldSetErrorCodeWhenCauseProvided() {

            // Arrange
            final RuntimeException cause = new RuntimeException(ROOT_CAUSE_MESSAGE);

            // Act
            final SerializationException exception = new SerializationException(CAUSE_MESSAGE, cause);

            // Assert
            assertThat(exception.getCode()).isEqualTo(EXPECTED_CODE);
        }

        @Test
        void shouldPreserveMessageWhenCauseProvided() {

            // Arrange
            final RuntimeException cause = new RuntimeException(ROOT_CAUSE_MESSAGE);

            // Act
            final SerializationException exception = new SerializationException(CAUSE_MESSAGE, cause);

            // Assert
            assertThat(exception.getMessage()).isEqualTo(CAUSE_MESSAGE);
        }

        @Test
        void shouldPreserveCauseWhenCauseProvided() {

            // Arrange
            final RuntimeException cause = new RuntimeException(ROOT_CAUSE_MESSAGE);

            // Act
            final SerializationException exception = new SerializationException(CAUSE_MESSAGE, cause);

            // Assert
            assertThat(exception.getCause()).isEqualTo(cause);
        }
    }
}
