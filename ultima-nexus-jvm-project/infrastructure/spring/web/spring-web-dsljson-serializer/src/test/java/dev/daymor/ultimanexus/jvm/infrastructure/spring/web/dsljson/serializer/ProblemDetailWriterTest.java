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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ProblemDetailWriter} serialization of
 * {@link ProblemDetail} to JSON using DSL-JSON.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemDetailWriterTest {

    /** The URI string for the default problem type. */
    private static final String ABOUT_BLANK = "about:blank";

    /** The validation extension member. */
    private static final String ERRORS = "errors";

    /** JSON fragment for the type field with about:blank value. */
    private static final String TYPE_ABOUT_BLANK_JSON = "\"type\":\"about:blank\"";

    /** Test integer value for numeric property assertions. */
    private static final int TEST_INT = 42;

    /** Test long value for numeric property assertions. */
    private static final long TEST_LONG = 123_456_789L;

    /** Test double value for numeric property assertions. */
    private static final double TEST_DOUBLE = 9.99;

    /** Test float value for numeric property assertions. */
    private static final float TEST_FLOAT = 1.5F;

    /** The DSL-JSON instance with ProblemDetailWriter registered. */
    private DslJson<Object> dslJson;

    @BeforeEach
    void setUp() {

        dslJson = new DslJson<>(Settings.withRuntime());
        dslJson.registerWriter(ProblemDetail.class, new ProblemDetailWriter());
    }

    private String serialize(@Nullable final ProblemDetail problem) throws IOException {

        final ByteArrayOutputStream os = new ByteArrayOutputStream();
        dslJson.serialize(problem, os);
        return os.toString(StandardCharsets.UTF_8);
    }

    private ProblemDetail badRequestProblem() {

        final ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(URI.create(ABOUT_BLANK));
        return problem;
    }

    @Nested
    class WriteTests {

        @Test
        void shouldWriteNullAsJsonNull() throws IOException {

            // Act
            final String result = serialize(null);

            // Assert
            assertThat(result).isEqualTo("null");
        }

        @Test
        void shouldWriteProblemDetailWithAllFields() throws IOException {

            // Arrange
            final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "Entity not found");
            problem.setType(URI.create(ABOUT_BLANK));
            problem.setTitle("Not Found");
            problem.setInstance(URI.create("/items/42"));

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains(TYPE_ABOUT_BLANK_JSON);
            assertThat(result).contains("\"title\":\"Not Found\"");
            assertThat(result).contains("\"status\":404");
            assertThat(result).contains("\"detail\":\"Entity not found\"");
            assertThat(result).contains("\"instance\":\"/items/42\"");
        }

        @Test
        void shouldWriteProblemDetailWithMinimalFields() throws IOException {

            // Arrange
            final ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
            problem.setType(URI.create(ABOUT_BLANK));

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains(TYPE_ABOUT_BLANK_JSON);
            assertThat(result).contains("\"status\":400");
            assertThat(result).doesNotContain("\"detail\"");
        }

        @Test
        void shouldWriteAdditionalStringProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("custom", "value");

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"custom\":\"value\"");
        }

        @Test
        void shouldWriteNestedMapInProperties() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("nested", Map.of("key", "val"));

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"nested\":{\"key\":\"val\"}");
        }
    }

    @Nested
    class WritePropertyTypeTests {

        @Test
        void shouldWriteIntegerProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("count", TEST_INT);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"count\":42");
        }

        @Test
        void shouldWriteLongProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("timestamp", TEST_LONG);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"timestamp\":123456789");
        }

        @Test
        void shouldWriteDoubleProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("ratio", TEST_DOUBLE);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"ratio\":9.99");
        }

        @Test
        void shouldWriteFloatProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("score", TEST_FLOAT);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"score\":1.5");
        }

        @Test
        void shouldWriteBooleanProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("active", Boolean.TRUE);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"active\":true");
        }

        @Test
        void shouldWriteByteArrayProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            final byte[] data = {
                1, 2, 3
            };
            problem.setProperty("data", data);

            // Act
            final String result = serialize(problem);

            // Assert
            final String expected = Base64.getEncoder().encodeToString(data);
            assertThat(result).contains("\"data\":\"" + expected + "\"");
        }

        @Test
        void shouldWriteIterableProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty(ERRORS, List.of("field required", "too short"));

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"errors\":[\"field required\",\"too short\"]");
        }

        @Test
        void shouldWriteEachValidationEntryAsObjectWhenErrorsHoldMaps() throws IOException {

            // Arrange
            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("field", "name");
            entry.put("message", "must not be blank");
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty(ERRORS, List.of(entry));

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).contains("\"errors\":[{\"field\":\"name\",\"message\":\"must not be blank\"}]");
        }
    }

    @Nested
    class WriteSkipEmptyTests {

        @Test
        void shouldSkipNullPropertyValue() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("ref", null);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).doesNotContain("\"ref\"");
        }

        @Test
        void shouldSkipEmptyStringProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("note", "");

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).doesNotContain("\"note\"");
        }

        @Test
        void shouldSkipEmptyListProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("tags", List.of());

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).doesNotContain("\"tags\"");
        }

        @Test
        void shouldSkipEmptyMapProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("meta", Map.of());

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).doesNotContain("\"meta\"");
        }

        @Test
        void shouldSkipEmptyArrayProperty() throws IOException {

            // Arrange
            final ProblemDetail problem = badRequestProblem();
            problem.setProperty("ids", new int[0]);

            // Act
            final String result = serialize(problem);

            // Assert
            assertThat(result).doesNotContain("\"ids\"");
        }
    }
}
