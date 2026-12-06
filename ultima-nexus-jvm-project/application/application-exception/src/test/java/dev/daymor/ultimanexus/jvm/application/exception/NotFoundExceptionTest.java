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

import java.util.UUID;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NotFoundException} message formatting.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NotFoundExceptionTest {

    /** The not_found error code. */
    private static final String NOT_FOUND_CODE = "not_found";

    /** Object name used for testing. */
    private static final String OBJECT_NAME = "Company";

    /** Test UUID. */
    private static final UUID TEST_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Nested
    class ConstructorWithNameTests {

        @Test
        void shouldFormatMessageWhenCreatedWithName() {

            // Arrange / Act
            final NotFoundException exception = new NotFoundException(OBJECT_NAME);

            // Assert
            assertThat(exception.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(exception.getMessage()).isEqualTo("Company not found");
        }
    }

    @Nested
    class ConstructorWithNameAndIdTests {

        @Test
        void shouldFormatMessageWhenCreatedWithNameAndId() {

            // Arrange / Act
            final NotFoundException exception = new NotFoundException(OBJECT_NAME, TEST_ID);

            // Assert
            assertThat(exception.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(exception.getMessage()).isEqualTo("Company not found with ID : " + TEST_ID);
        }
    }

    @Nested
    class ConstructorWithClassAndIdTests {

        @Test
        void shouldUseSimpleNameWhenCreatedWithClass() {

            // Arrange / Act
            final NotFoundException exception = new NotFoundException(String.class, TEST_ID);

            // Assert
            assertThat(exception.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(exception.getMessage()).isEqualTo("String not found with ID : " + TEST_ID);
        }
    }
}
