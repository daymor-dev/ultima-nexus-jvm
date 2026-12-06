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
 * Unit tests for {@link BaseException} construction and error conversion.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BaseExceptionTest {

    /** The invalid_input error code. */
    private static final String INVALID_INPUT_CODE = "invalid_input";

    /** The not_found error code. */
    private static final String NOT_FOUND_CODE = "not_found";

    /** Error message used for testing. */
    private static final String MESSAGE = "Something went wrong";

    /** Secondary error message for testing. */
    private static final String BAD_INPUT_MESSAGE = "bad input";

    @Nested
    class ConstructorTests {

        @Test
        void shouldStoreCodeAndMessageWhenCreatedWithoutCause() {

            // Arrange / Act
            final BaseException exception = new InvalidInputException(MESSAGE);

            // Assert
            assertThat(exception.getCode()).isEqualTo(INVALID_INPUT_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isNull();
        }

        @Test
        void shouldStoreCodeMessageAndCauseWhenCreatedWithCause() {

            // Arrange
            final Throwable cause = new RuntimeException("root cause");

            // Act
            final BaseException exception = new InvalidInputException(MESSAGE, cause);

            // Assert
            assertThat(exception.getCode()).isEqualTo(INVALID_INPUT_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isSameAs(cause);
        }
    }

    @Nested
    class ToErrorTests {

        @Test
        void shouldConvertToBaseErrorWhenToErrorCalled() {

            // Arrange
            final BaseException exception = new NotFoundException("Entity");

            // Act
            final BaseError error = exception.toError();

            // Assert
            assertThat(error.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(error.getMessage()).isEqualTo("Entity not found");
        }

        @Test
        void shouldPreserveCodeAndMessageWhenConverted() {

            // Arrange
            final BaseException exception = new InvalidInputException(BAD_INPUT_MESSAGE);

            // Act
            final BaseError error = exception.toError();

            // Assert
            assertThat(error.getCode()).isEqualTo(INVALID_INPUT_CODE);
            assertThat(error.getMessage()).isEqualTo(BAD_INPUT_MESSAGE);
        }
    }
}
