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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringBaseWebAdapterException} construction and
 * {@link ProblemDetail} mapping from application exceptions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringBaseWebAdapterExceptionTest {

    /** Error message for not found. */
    private static final String NOT_FOUND_MESSAGE = "Company not found";

    /** Error message for invalid input. */
    private static final String INVALID_INPUT_MESSAGE = "bad input";

    @Nested
    class ConstructorTests {

        @Test
        void shouldMapNotFoundExceptionTo404() {

            // Arrange
            final NotFoundException notFound = new NotFoundException("Company");
            final WebAdapterException webException = new WebAdapterException(notFound);

            // Act
            final SpringBaseWebAdapterException exception = new SpringBaseWebAdapterException(webException);

            // Assert
            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            final ProblemDetail detail = exception.getBody();
            assertThat(detail.getDetail()).isEqualTo(NOT_FOUND_MESSAGE);
            assertThat(detail.getTitle()).isEqualTo("not_found");
        }

        @Test
        void shouldMapInvalidInputExceptionTo400() {

            // Arrange
            final InvalidInputException invalidInput = new InvalidInputException(INVALID_INPUT_MESSAGE);
            final WebAdapterException webException = new WebAdapterException(invalidInput);

            // Act
            final SpringBaseWebAdapterException exception = new SpringBaseWebAdapterException(webException);

            // Assert
            assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            final ProblemDetail detail = exception.getBody();
            assertThat(detail.getDetail()).isEqualTo(INVALID_INPUT_MESSAGE);
            assertThat(detail.getTitle()).isEqualTo("invalid_input");
        }
    }
}
