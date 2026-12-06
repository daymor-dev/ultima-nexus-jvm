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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProblemDetailReader} deserialization of
 * {@link ProblemDetail} from JSON using DSL-JSON.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemDetailReaderTest {

    /** The URI string for the default problem type. */
    private static final String ABOUT_BLANK = "about:blank";

    /** HTTP 404 Not Found status code. */
    private static final int HTTP_NOT_FOUND = 404;

    /** HTTP 500 Internal Server Error status code. */
    private static final int HTTP_INTERNAL_SERVER_ERROR = 500;

    /** Expected error message for invalid URI formats. */
    private static final String INVALID_URI_FORMAT = "Invalid URI format";

    /** The DSL-JSON instance with ProblemDetailReader registered. */
    private DslJson<Object> dslJson;

    @BeforeEach
    void setUp() {

        dslJson = new DslJson<>(Settings.withRuntime());
        dslJson.registerReader(ProblemDetail.class, new ProblemDetailReader());
    }

    private ProblemDetail deserialize(final String json) throws IOException {

        final byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return dslJson.deserialize(ProblemDetail.class, bytes, bytes.length);
    }

    @Nested
    class ReadTests {

        @Test
        void shouldReadProblemDetailWithAllFields() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","title":"Not Found",\
                                "status":404,"detail":"Entity not found",\
                                "instance":"/items/42"}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getType()).isEqualTo(URI.create(ABOUT_BLANK));
            assertThat(result.getTitle()).isEqualTo("Not Found");
            assertThat(result.getStatus()).isEqualTo(HTTP_NOT_FOUND);
            assertThat(result.getDetail()).isEqualTo("Entity not found");
            assertThat(result.getInstance()).isEqualTo(URI.create("/items/42"));
        }

        @Test
        void shouldReadProblemDetailWithMinimalFields() throws IOException {

            // Arrange
            final String json = "{\"type\":\"about:blank\",\"status\":500}";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getType()).isEqualTo(URI.create(ABOUT_BLANK));
            assertThat(result.getStatus()).isEqualTo(HTTP_INTERNAL_SERVER_ERROR);
            assertThat(result.getDetail()).isNull();
        }

        @Test
        void shouldDefaultTypeWhenFieldMissing() throws IOException {

            // Arrange — RFC 9457 makes `type` optional and defines its absence as about:blank, the
            // shape Spring emits for every framework error.
            final String json = "{\"status\":404,\"title\":\"Not Found\"}";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getType()).hasToString(ABOUT_BLANK);
            assertThat(result.getStatus()).isEqualTo(HTTP_NOT_FOUND);
        }

        @Test
        void shouldReadNullWhenJsonNull() throws IOException {

            // Arrange
            final String json = "null";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNull();
        }

        @Test
        void shouldReadAdditionalStringProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "custom":"value","count":42}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getProperties()).containsEntry("custom", "value");
        }

        @Test
        void shouldReadBooleanProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "active":true,"deleted":false}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getProperties()).containsEntry("active", true).containsEntry("deleted", false);
        }

        @Test
        void shouldReadNullProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "ref":null}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getProperties()).containsEntry("ref", null);
        }

        @Test
        void shouldReadNestedObjectProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "context":{"field":"name","reason":"blank"}}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            @SuppressWarnings("unchecked")
            final Map<String, Object> context = (Map<String, Object>) result.getProperties().get("context");
            assertThat(context).containsEntry("field", "name").containsEntry("reason", "blank");
        }

        @Test
        void shouldReadArrayProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "errors":["field required","too short"]}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            @SuppressWarnings("unchecked")
            final List<Object> errors = (List<Object>) result.getProperties().get("errors");
            assertThat(errors).containsExactly("field required", "too short");
        }

        @Test
        void shouldReadNumericProperty() throws IOException {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "retryAfter":30}""";

            // Act
            final ProblemDetail result = deserialize(json);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.getProperties().get("retryAfter")).isInstanceOf(Number.class);
        }
    }

    @Nested
    class ReadErrorTests {

        @Test
        void shouldThrowWhenInvalidTypeUri() {

            // Arrange
            final String json = "{\"type\":\"not a valid uri[]\",\"status\":400}";

            // Act / Assert
            assertThatThrownBy(() -> deserialize(json)).isInstanceOf(IOException.class)
                .hasMessageContaining(INVALID_URI_FORMAT);
        }

        @Test
        void shouldThrowWhenInvalidInstanceUri() {

            // Arrange
            final String json = """
                                {"type":"about:blank","status":400,\
                                "instance":"not a valid uri[]"}""";

            // Act / Assert
            assertThatThrownBy(() -> deserialize(json)).isInstanceOf(IOException.class)
                .hasMessageContaining(INVALID_URI_FORMAT);
        }
    }
}
