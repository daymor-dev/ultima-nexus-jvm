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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WebError} construction, validation, and builder.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebErrorTest {

    /** The default about:blank URI used when no type is specified. */
    private static final URI ABOUT_BLANK = URI.create("about:blank");

    /** Error code for not-found errors. */
    private static final String NOT_FOUND_CODE = "not_found";

    /** Generic error code used across tests. */
    private static final String ERROR_CODE = "error";

    /** Detail message for not-found errors. */
    private static final String NOT_FOUND_DETAIL = "Entity not found";

    /** Generic detail message used across tests. */
    private static final String DETAIL = "detail";

    /** Minimum valid HTTP status code. */
    private static final int MIN_STATUS = 100;

    /** Maximum valid HTTP status code. */
    private static final int MAX_STATUS = 599;

    /** Status code just below the valid range. */
    private static final int BELOW_MIN_STATUS = 99;

    /** Status code just above the valid range. */
    private static final int ABOVE_MAX_STATUS = 600;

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

    /** Code used in builder tests. */
    private static final String INVALID_INPUT_CODE = "invalid_input";

    /** Message used in builder tests. */
    private static final String VALIDATION_FAILED = "Validation failed";

    @Nested
    class ThreeArgConstructorTests {

        @Test
        void shouldCreateWebErrorWhenValidStatusProvided() {

            // Act
            final WebError error = new WebError(HttpURLConnection.HTTP_NOT_FOUND, NOT_FOUND_CODE, NOT_FOUND_DETAIL);

            // Assert
            assertThat(error.getStatus()).isEqualTo(HttpURLConnection.HTTP_NOT_FOUND);
            assertThat(error.getCode()).isEqualTo(NOT_FOUND_CODE);
            assertThat(error.getMessage()).isEqualTo(NOT_FOUND_DETAIL);
            assertThat(error.getType()).isEqualTo(ABOUT_BLANK);
            assertThat(error.getInstance()).isNull();
            assertThat(error.getProperties()).isNull();
        }
    }

    @Nested
    class SixArgConstructorTests {

        @Test
        void shouldSetAboutBlankWhenTypeIsNull() {

            // Act
            final WebError error
                = new WebError(HttpURLConnection.HTTP_INTERNAL_ERROR, null, ERROR_CODE, DETAIL, null, null);

            // Assert
            assertThat(error.getType()).isEqualTo(ABOUT_BLANK);
        }

        @Test
        void shouldPreserveTypeWhenProvided() {

            // Arrange
            final URI type = URI.create("/errors/not-found");

            // Act
            final WebError error
                = new WebError(HttpURLConnection.HTTP_NOT_FOUND, type, NOT_FOUND_CODE, DETAIL, null, null);

            // Assert
            assertThat(error.getType()).isEqualTo(type);
        }

        @Test
        void shouldPreserveInstanceWhenProvided() {

            // Arrange
            final URI instance = URI.create("/api/companies/123");

            // Act
            final WebError error
                = new WebError(HttpURLConnection.HTTP_NOT_FOUND, null, NOT_FOUND_CODE, DETAIL, instance, null);

            // Assert
            assertThat(error.getInstance()).isEqualTo(instance);
        }

        @Test
        void shouldDefensivelyCopyPropertiesWhenProvided() {

            // Arrange
            final Map<String, Object> props = new HashMap<>();
            props.put(PROP_KEY, PROP_VALUE);

            // Act
            final WebError error
                = new WebError(HttpURLConnection.HTTP_BAD_REQUEST, null, ERROR_CODE, DETAIL, null, props);
            props.put(EXTRA_KEY, "ignored");

            // Assert
            assertThat(error.getProperties()).containsEntry(PROP_KEY, PROP_VALUE).doesNotContainKey(EXTRA_KEY);
        }

        @Test
        void shouldSetPropertiesToNullWhenNotProvided() {

            // Act
            final WebError error
                = new WebError(HttpURLConnection.HTTP_BAD_REQUEST, null, ERROR_CODE, DETAIL, null, null);

            // Assert
            assertThat(error.getProperties()).isNull();
        }
    }

    @Nested
    class StatusValidationTests {

        @Test
        void shouldAcceptMinimumValidStatus() {

            // Act
            final WebError error = new WebError(MIN_STATUS, "info", "continue");

            // Assert
            assertThat(error.getStatus()).isEqualTo(MIN_STATUS);
        }

        @Test
        void shouldAcceptMaximumValidStatus() {

            // Act
            final WebError error = new WebError(MAX_STATUS, ERROR_CODE, "network");

            // Assert
            assertThat(error.getStatus()).isEqualTo(MAX_STATUS);
        }

        @Test
        void shouldThrowExceptionWhenStatusBelowMinimum() {

            // Act & Assert
            assertThatThrownBy(() -> new WebError(BELOW_MIN_STATUS, "bad", DETAIL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(MIN_STATUS))
                .hasMessageContaining(String.valueOf(MAX_STATUS));
        }

        @Test
        void shouldThrowExceptionWhenStatusAboveMaximum() {

            // Act & Assert
            assertThatThrownBy(() -> new WebError(ABOVE_MAX_STATUS, "bad", DETAIL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(MIN_STATUS))
                .hasMessageContaining(String.valueOf(MAX_STATUS));
        }
    }

    @Nested
    class BuilderTests {

        @Test
        void shouldBuildWebErrorWithAllFieldsWhenBuilderUsed() {

            // Arrange
            final URI type = URI.create("/errors/bad-request");
            final URI instance = URI.create("/api/companies");
            final Map<String, Object> props = Map.of(FIELD_KEY, NAME_VALUE);

            // Act
            final WebError error = WebError.builder()
                .status(HttpURLConnection.HTTP_BAD_REQUEST)
                .code(INVALID_INPUT_CODE)
                .message(VALIDATION_FAILED)
                .type(type)
                .instance(instance)
                .properties(props)
                .build();

            // Assert
            assertThat(error.getStatus()).isEqualTo(HttpURLConnection.HTTP_BAD_REQUEST);
            assertThat(error.getCode()).isEqualTo(INVALID_INPUT_CODE);
            assertThat(error.getMessage()).isEqualTo(VALIDATION_FAILED);
            assertThat(error.getType()).isEqualTo(type);
            assertThat(error.getInstance()).isEqualTo(instance);
            assertThat(error.getProperties()).containsEntry(FIELD_KEY, NAME_VALUE);
        }
    }
}
