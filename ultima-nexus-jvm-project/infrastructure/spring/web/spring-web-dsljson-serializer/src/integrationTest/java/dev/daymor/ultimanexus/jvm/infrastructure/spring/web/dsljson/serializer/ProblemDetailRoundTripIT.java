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
import java.util.List;
import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ProblemDetailWriter} and
 * {@link ProblemDetailReader} verifying round-trip serialization
 * of Spring {@link ProblemDetail} through DSL-JSON.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProblemDetailRoundTripIT {

    /** Standard type URI for problem details. */
    private static final String ABOUT_BLANK = "about:blank";

    /** HTTP 404 status code. */
    private static final int STATUS_404 = 404;

    /** HTTP 400 status code. */
    private static final int STATUS_400 = 400;

    /** HTTP 500 status code. */
    private static final int STATUS_500 = 500;

    /** Title for not-found problems. */
    private static final String NOT_FOUND = "Not Found";

    /** Detail message for not-found problems. */
    private static final String ENTITY_NOT_FOUND = "Entity not found";

    /** Instance URI path for tests. */
    private static final String INSTANCE_PATH = "/api/companies/42";

    /** Custom type URI for validation problems. */
    private static final String VALIDATION_TYPE = "https://example.com/probs/validation";

    /** Key used for custom properties. */
    private static final String ERRORS_KEY = "errors";

    /** Key used for nested map properties. */
    private static final String FIELD_KEY = "field";

    /** Key used for nested map message. */
    private static final String MESSAGE_KEY = "message";

    /** Test field name for validation errors. */
    private static final String NAME_FIELD = "name";

    /** Test validation message. */
    private static final String MUST_NOT_BE_BLANK = "must not be blank";

    /** First test error message. */
    private static final String ERROR_ONE = "error one";

    /** Second test error message. */
    private static final String ERROR_TWO = "error two";

    /** Retryable property key. */
    private static final String RETRYABLE_KEY = "retryable";

    /** Max retries property key. */
    private static final String MAX_RETRIES_KEY = "maxRetries";

    /** The DSL-JSON instance with ProblemDetail support. */
    private DslJson<Object> dslJson;

    @BeforeEach
    void setUp() {

        dslJson = new DslJson<>(Settings.withRuntime());
        new ProblemDetailDslJsonCustomizer().customize(dslJson);
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with all fields")
    void shouldRoundTripProblemDetailWithAllFields() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ENTITY_NOT_FOUND);
        original.setType(URI.create(ABOUT_BLANK));
        original.setTitle(NOT_FOUND);
        original.setInstance(URI.create(INSTANCE_PATH));

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getType().toString()).isEqualTo(ABOUT_BLANK);
        assertThat(result.getTitle()).isEqualTo(NOT_FOUND);
        assertThat(result.getStatus()).isEqualTo(STATUS_404);
        assertThat(result.getDetail()).isEqualTo(ENTITY_NOT_FOUND);
        assertThat(result.getInstance()).isEqualTo(URI.create(INSTANCE_PATH));
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with minimal fields")
    void shouldRoundTripProblemDetailWithMinimalFields() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.INTERNAL_SERVER_ERROR);
        original.setType(URI.create(ABOUT_BLANK));

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getType().toString()).isEqualTo(ABOUT_BLANK);
        assertThat(result.getStatus()).isEqualTo(STATUS_500);
        assertThat(result.getDetail()).isNull();
        assertThat(result.getInstance()).isNull();
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with string properties")
    void shouldRoundTripProblemDetailWithStringProperties() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        original.setType(URI.create(VALIDATION_TYPE));
        original.setTitle("Validation Error");
        original.setProperty(FIELD_KEY, NAME_FIELD);
        original.setProperty(MESSAGE_KEY, MUST_NOT_BE_BLANK);

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(STATUS_400);
        assertThat(result.getProperties()).containsEntry(FIELD_KEY, NAME_FIELD)
            .containsEntry(MESSAGE_KEY, MUST_NOT_BE_BLANK);
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with list property")
    void shouldRoundTripProblemDetailWithListProperty() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        original.setType(URI.create(VALIDATION_TYPE));
        original.setProperty(ERRORS_KEY, List.of(ERROR_ONE, ERROR_TWO));

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getProperties()).containsKey(ERRORS_KEY);
        @SuppressWarnings("unchecked")
        final List<String> errors = (List<String>) result.getProperties().get(ERRORS_KEY);
        assertThat(errors).containsExactly(ERROR_ONE, ERROR_TWO);
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with nested map" + " property")
    void shouldRoundTripProblemDetailWithNestedMapProperty() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        original.setType(URI.create(VALIDATION_TYPE));
        final Map<String, Object> nested = Map.of(FIELD_KEY, NAME_FIELD, MESSAGE_KEY, MUST_NOT_BE_BLANK);
        original.setProperty(ERRORS_KEY, nested);

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        @SuppressWarnings("unchecked")
        final Map<String, Object> resultNested = (Map<String, Object>) result.getProperties().get(ERRORS_KEY);
        assertThat(resultNested).containsEntry(FIELD_KEY, NAME_FIELD).containsEntry(MESSAGE_KEY, MUST_NOT_BE_BLANK);
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with boolean property")
    void shouldRoundTripProblemDetailWithBooleanProperty() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        original.setType(URI.create(ABOUT_BLANK));
        original.setProperty(RETRYABLE_KEY, true);

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getProperties()).containsEntry(RETRYABLE_KEY, true);
    }

    @Test
    @DisplayName("Should round-trip ProblemDetail with integer property")
    void shouldRoundTripProblemDetailWithIntegerProperty() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        original.setType(URI.create(ABOUT_BLANK));
        final int maxRetries = 3;
        original.setProperty(MAX_RETRIES_KEY, maxRetries);

        // Act
        final byte[] json = serialize(original);
        final ProblemDetail result = deserialize(json);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getProperties()).containsKey(MAX_RETRIES_KEY);
    }

    @Test
    @DisplayName("Should serialize null ProblemDetail as null")
    void shouldSerializeNullProblemDetailAsNull() {

        // Arrange
        final JsonWriter writer = dslJson.newWriter();
        final ProblemDetailWriter problemDetailWriter = new ProblemDetailWriter();

        // Act
        problemDetailWriter.write(writer, null);

        // Assert
        final String json = writer.toString();
        assertThat(json).isEqualTo("null");
    }

    @Test
    @DisplayName("Should serialize ProblemDetail with empty properties")
    void shouldSerializeProblemDetailWithEmptyProperties() throws IOException {

        // Arrange
        final ProblemDetail original = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        original.setType(URI.create(ABOUT_BLANK));
        original.setTitle(NOT_FOUND);

        // Act
        final byte[] json = serialize(original);
        final String jsonStr = new String(json, StandardCharsets.UTF_8);

        // Assert
        assertThat(jsonStr).contains("\"type\"")
            .contains("\"title\"")
            .contains("\"status\"")
            .doesNotContain("\"detail\"")
            .doesNotContain("\"instance\"");
    }

    private byte[] serialize(final ProblemDetail problem) throws IOException {

        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        dslJson.serialize(problem, out);
        return out.toByteArray();
    }

    private ProblemDetail deserialize(final byte[] json) throws IOException {

        return dslJson.deserialize(ProblemDetail.class, json, json.length);
    }
}
