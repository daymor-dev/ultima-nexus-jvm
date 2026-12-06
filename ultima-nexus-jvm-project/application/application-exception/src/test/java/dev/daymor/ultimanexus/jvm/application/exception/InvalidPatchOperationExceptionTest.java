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
 * Unit tests for {@link InvalidPatchOperationException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InvalidPatchOperationExceptionTest {

    /** The invalid_patch_operation error code. */
    private static final String INVALID_PATCH_OPERATION_CODE = "invalid_patch_operation";

    /** Error message used for testing. */
    private static final String MESSAGE = "'add' requires a 'value' field";

    @Nested
    class ConstructorWithMessageTests {

        @Test
        void shouldSetCodeAndMessageWhenCreatedWithMessage() {

            // Arrange / Act
            final InvalidPatchOperationException exception = new InvalidPatchOperationException(MESSAGE);

            // Assert
            assertThat(exception.getCode()).isEqualTo(INVALID_PATCH_OPERATION_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class ConstructorWithMessageAndCauseTests {

        @Test
        void shouldSetCauseWhenCreatedWithMessageAndCause() {

            // Arrange
            final Throwable cause = new IllegalArgumentException("malformed pointer");

            // Act
            final InvalidPatchOperationException exception = new InvalidPatchOperationException(MESSAGE, cause);

            // Assert
            assertThat(exception.getCode()).isEqualTo(INVALID_PATCH_OPERATION_CODE);
            assertThat(exception.getMessage()).isEqualTo(MESSAGE);
            assertThat(exception.getCause()).isSameAs(cause);
        }
    }
}
