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

package dev.daymor.ultimanexus.jvm.adapter.input.web.exception;

import java.net.HttpURLConnection;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebException} constructors and error conversion.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebExceptionTest {

    /** Error code for not-found errors. */
    private static final String NOT_FOUND_CODE = "not_found";

    /** Detail message for not-found errors. */
    private static final String NOT_FOUND_DETAIL = "Entity not found";

    /** Generic error code used across tests. */
    private static final String ERROR_CODE = "error";

    /** Generic detail message used across tests. */
    private static final String DETAIL = "detail";

    /** Detail message for the four-arg constructor tests. */
    private static final String SOMETHING_FAILED = "Something failed";

    /** URI for bad-request error type. */
    private static final URI BAD_REQUEST_TYPE = URI.create("/errors/bad-request");

    /** URI for an API resource instance. */
    private static final URI COMPANIES_INSTANCE = URI.create("/api/companies/123");

    /** Property key used in defensive-copy tests. */
    private static final String PROP_KEY = "key";

    /** Property value used in defensive-copy tests. */
    private static final String PROP_VALUE = "value";

    /** Property key used to verify defensive copy isolation. */
    private static final String EXTRA_KEY = "extra";

    /** Property key for a field name entry. */
    private static final String FIELD_KEY = "field";

    /** Property value representing a field name. */
    private static final String NAME_VALUE = "name";

    @Nested
    class ThreeArgConstructorTests {

        @Test
        void shouldCreateWebExceptionWhenThreeArgsProvided() {

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND_CODE, NOT_FOUND_DETAIL);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
            assertThat(exception.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(exception.getMessage()).isEqualTo(NOT_FOUND_DETAIL);
            assertThat(exception.getType()).isNull();
            assertThat(exception.getProperties()).isNull();
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class FourArgConstructorTests {

        @Test
        void shouldCreateWebExceptionWhenCauseProvided() {

            // Arrange
            final RuntimeException cause = new RuntimeException("root cause");

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_INTERNAL_ERROR, ERROR_CODE, SOMETHING_FAILED, cause);

            // Assert
            assertThat(exception.getStatus()).isEqualTo(HttpURLConnection.HTTP_INTERNAL_ERROR);
            assertThat(exception.getCause()).isEqualTo(cause);
        }

        @Test
        void shouldCreateWebExceptionWhenCauseIsNull() {

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_INTERNAL_ERROR, ERROR_CODE, SOMETHING_FAILED, null);

            // Assert
            assertThat(exception.getCause()).isNull();
        }
    }

    @Nested
    class FullConstructorTests {

        @Test
        void shouldDefensivelyCopyPropertiesWhenProvided() {

            // Arrange
            final Map<String, Object> props = new HashMap<>();
            props.put(PROP_KEY, PROP_VALUE);

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_BAD_REQUEST, null, ERROR_CODE, DETAIL, props);
            props.put(EXTRA_KEY, "ignored");

            // Assert
            assertThat(exception.getProperties()).containsEntry(PROP_KEY, PROP_VALUE).doesNotContainKey(EXTRA_KEY);
        }

        @Test
        void shouldSetPropertiesToNullWhenNotProvided() {

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_BAD_REQUEST, null, ERROR_CODE, DETAIL, null);

            // Assert
            assertThat(exception.getProperties()).isNull();
        }

        @Test
        void shouldPreserveTypeWhenProvided() {

            // Act
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_BAD_REQUEST, BAD_REQUEST_TYPE, ERROR_CODE, DETAIL, null);

            // Assert
            assertThat(exception.getType()).isEqualTo(BAD_REQUEST_TYPE);
        }
    }

    @Nested
    class ToErrorTests {

        @Test
        void shouldConvertToWebErrorWithNullPathWhenToErrorCalled() {

            // Arrange
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND_CODE, NOT_FOUND_DETAIL);

            // Act
            final WebError error = exception.toError();

            // Assert
            assertThat(error.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
            assertThat(error.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(error.getMessage()).isEqualTo(NOT_FOUND_DETAIL);
            assertThat(error.getInstance()).isNull();
        }
    }

    @Nested
    class ToWebErrorTests {

        @Test
        void shouldSetInstanceWhenPathProvided() {

            // Arrange
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND_CODE, NOT_FOUND_DETAIL);

            // Act
            final WebError error = exception.toWebError(COMPANIES_INSTANCE.getPath());

            // Assert
            assertThat(error.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
            assertThat(error.getInstance()).isEqualTo(COMPANIES_INSTANCE);
        }

        @Test
        void shouldNotSetInstanceWhenPathIsNull() {

            // Arrange
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND_CODE, NOT_FOUND_DETAIL);

            // Act
            final WebError error = exception.toWebError(null);

            // Assert
            assertThat(error.getInstance()).isNull();
        }

        @Test
        void shouldPreserveTypeAndPropertiesWhenConverting() {

            // Arrange
            final Map<String, Object> props = Map.of(FIELD_KEY, NAME_VALUE);
            final WebException exception
                = new StubWebException(HttpURLConnection.HTTP_BAD_REQUEST, BAD_REQUEST_TYPE, ERROR_CODE, DETAIL, props);

            // Act
            final WebError error = exception.toWebError("/api/companies");

            // Assert
            assertThat(error.getType()).isEqualTo(BAD_REQUEST_TYPE);
            assertThat(error.getProperties()).containsEntry(FIELD_KEY, NAME_VALUE);
        }
    }

    /**
     * Concrete subclass for testing the protected constructors.
     */
    private static final class StubWebException extends WebException {

        private static final long serialVersionUID = 1L;

        StubWebException(final int status, final String title, final String detail) {

            super(status, title, detail);
        }

        StubWebException(final int status, final String title, final String detail, final Throwable cause) {

            super(status, title, detail, cause);
        }

        StubWebException(
            final int status, final URI type, final String title, final String detail,
            final Map<String, Object> properties) {

            super(status, type, title, detail, properties);
        }
    }
}
