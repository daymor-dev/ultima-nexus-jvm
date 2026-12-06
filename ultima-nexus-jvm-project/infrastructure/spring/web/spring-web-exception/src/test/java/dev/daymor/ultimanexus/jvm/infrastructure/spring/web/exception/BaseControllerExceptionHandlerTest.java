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

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.context.request.WebRequest;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BaseControllerExceptionHandler} exception handling
 * and {@link ResponseEntity} creation from application exceptions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class BaseControllerExceptionHandlerTest {

    /** Entity type name used in exception messages. */
    private static final String ENTITY_TYPE = "Company";

    /** The mocked web request. */
    @Mock
    private WebRequest webRequest;

    /** The handler under test. */
    private final StubExceptionHandler handler = new StubExceptionHandler();

    @Nested
    class AdaptBaseExceptionTests {

        @Test
        void shouldAdaptNotFoundExceptionTo404() {

            // Arrange
            final NotFoundException exception = new NotFoundException(ENTITY_TYPE);

            // Act
            final ErrorResponseException result = handler.adaptBaseException(exception);

            // Assert
            assertThat(result).isInstanceOf(SpringBaseWebAdapterException.class);
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }

        @Test
        void shouldAdaptInvalidInputExceptionTo400() {

            // Arrange
            final InvalidInputException exception = new InvalidInputException("bad input");

            // Act
            final ErrorResponseException result = handler.adaptBaseException(exception);

            // Assert
            assertThat(result).isInstanceOf(SpringBaseWebAdapterException.class);
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        }

        @Test
        void shouldPreserveStatusWhenAlreadyWebException() {

            // Arrange
            final NotFoundException notFound = new NotFoundException(ENTITY_TYPE);
            final WebAdapterException webException = new WebAdapterException(notFound);

            // Act
            final ErrorResponseException result = handler.adaptBaseException(webException);

            // Assert
            assertThat(result).isInstanceOf(SpringBaseWebAdapterException.class);
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    class HandleBaseExceptionTests {

        @Test
        void shouldDelegateToHandleExceptionWhenCalled() {

            // Arrange
            final NotFoundException exception = new NotFoundException(ENTITY_TYPE);

            // Act
            final ResponseEntity<Object> result = handler.handleBaseException(exception, webRequest);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    /**
     * Stub implementation for testing the default methods.
     */
    private static final class StubExceptionHandler implements BaseControllerExceptionHandler {

        @Override
        @Nullable
        public ResponseEntity<Object> handleException(
            final Exception ex, @Nullable final Object body, final HttpHeaders headers, final HttpStatusCode statusCode,
            final WebRequest request) {

            return ResponseEntity.status(statusCode).body(body);
        }
    }
}
