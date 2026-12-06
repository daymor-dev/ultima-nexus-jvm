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
 * Unit tests for {@link BaseError} builder and serialization.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BaseErrorTest {

    /** Error code used for testing. */
    private static final String CODE = "test_code";

    /** Error message used for testing. */
    private static final String MESSAGE = "test message";

    /** Updated message used for toBuilder testing. */
    private static final String UPDATED_MESSAGE = "updated message";

    @Nested
    class BuilderTests {

        @Test
        void shouldBuildErrorWhenAllFieldsProvided() {

            // Arrange / Act
            final BaseError error = BaseError.builder().code(CODE).message(MESSAGE).build();

            // Assert
            assertThat(error.getCode()).isEqualTo(CODE);
            assertThat(error.getMessage()).isEqualTo(MESSAGE);
        }
    }

    @Nested
    class ToBuilderTests {

        @Test
        void shouldCopyFieldsWhenToBuilderUsed() {

            // Arrange
            final BaseError original = BaseError.builder().code(CODE).message(MESSAGE).build();

            // Act
            final BaseError copy = original.toBuilder().message(UPDATED_MESSAGE).build();

            // Assert
            assertThat(copy.getCode()).isEqualTo(CODE);
            assertThat(copy.getMessage()).isEqualTo(UPDATED_MESSAGE);
        }
    }

    @Nested
    class SerializableTests {

        @Test
        void shouldBeSerializableWhenCreated() {

            // Arrange / Act
            final BaseError error = BaseError.builder().code(CODE).message(MESSAGE).build();

            // Assert
            assertThat(error).isInstanceOf(java.io.Serializable.class);
        }
    }
}
