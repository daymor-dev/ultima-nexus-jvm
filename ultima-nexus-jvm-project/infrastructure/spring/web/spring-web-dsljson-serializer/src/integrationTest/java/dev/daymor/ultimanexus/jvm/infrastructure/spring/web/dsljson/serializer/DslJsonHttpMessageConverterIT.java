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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link DslJsonHttpMessageConverter} wired
 * with a real {@link DslJsonSerializer}. Verifies the full
 * read/write path through the Spring HTTP message converter
 * contract.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonHttpMessageConverterIT {

    /** JSON key for the name field. */
    private static final String NAME_KEY = "name";

    /** Test value for the name field. */
    private static final String ACME = "Acme";

    /** JSON key for the active field. */
    private static final String ACTIVE_KEY = "active";

    /** Test string value. */
    private static final String HELLO = "hello";

    /** JSON null literal. */
    private static final String NULL_JSON = "null";

    /** The converter under test. */
    private DslJsonHttpMessageConverter converter;

    @BeforeEach
    void setUp() {

        converter = new DslJsonHttpMessageConverter(new DslJsonSerializer());
    }

    @Test
    @DisplayName("Should support application/json media type")
    void shouldSupportApplicationJsonMediaType() {

        assertThat(converter.getSupportedMediaTypes()).contains(MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("Should write and read a map through converter")
    void shouldWriteAndReadMapThroughConverter() throws IOException {

        // Arrange
        final Map<String, Object> original = Map.of(NAME_KEY, ACME, ACTIVE_KEY, true);
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        // Act — write
        converter.write(original, MediaType.APPLICATION_JSON, outputMessage(out));
        final byte[] body = out.toByteArray();

        // Act — read
        @SuppressWarnings("unchecked")
        final Map<String, Object> result = (Map<String, Object>) converter.read(Map.class, inputMessage(body));

        // Assert
        assertThat(result).containsEntry(NAME_KEY, ACME).containsEntry(ACTIVE_KEY, true);
    }

    @Test
    @DisplayName("Should write a string value as JSON")
    void shouldWriteStringValueAsJson() throws IOException {

        // Arrange
        final ByteArrayOutputStream out = new ByteArrayOutputStream();

        // Act
        converter.write(HELLO, MediaType.APPLICATION_JSON, outputMessage(out));

        // Assert
        final String json = out.toString(StandardCharsets.UTF_8);
        assertThat(json).contains(HELLO);
    }

    @Test
    @DisplayName("Should throw HttpMessageNotReadableException" + " for null body")
    void shouldThrowNotReadableForNullBody() {

        // Arrange
        final byte[] nullJson = NULL_JSON.getBytes(StandardCharsets.UTF_8);
        final HttpInputMessage input = inputMessage(nullJson);

        // Act / Assert
        assertThatThrownBy(() -> converter.read(Map.class, input)).isInstanceOf(HttpMessageNotReadableException.class)
            .hasMessageContaining(NULL_JSON);
    }

    @Test
    @DisplayName("Should throw HttpMessageNotReadableException" + " for invalid JSON")
    void shouldThrowNotReadableForInvalidJson() {

        // Arrange
        final byte[] invalid = "{bad".getBytes(StandardCharsets.UTF_8);
        final HttpInputMessage input = inputMessage(invalid);

        // Act / Assert
        assertThatThrownBy(() -> converter.read(Map.class, input)).isInstanceOf(HttpMessageNotReadableException.class);
    }

    @Test
    @DisplayName("Should support the value types it encodes")
    void shouldSupportTheValueTypesItEncodes() {

        assertThat(converter.supports(Map.class)).isTrue();
        assertThat(converter.supports(ErrorResponse.class)).isTrue();
    }

    // A String body is a pre-rendered JSON document, not a value to encode: encoding it emits a
    // quoted, escaped string and the receiver parses a string where an object was meant. Spring's
    // StringHttpMessageConverter passes it through verbatim and Jackson's converter declines it for
    // the same reason, so declining is the correct behaviour and this pins it.
    @Test
    @DisplayName("Should decline the body types that are already rendered")
    void shouldDeclineTheBodyTypesThatAreAlreadyRendered() {

        assertThat(converter.supports(String.class)).isFalse();
        assertThat(converter.supports(byte[].class)).isFalse();
    }

    private static HttpInputMessage inputMessage(final byte[] body) {

        return new HttpInputMessage() {

            @Override
            public InputStream getBody() {

                return new ByteArrayInputStream(body);
            }

            @Override
            public HttpHeaders getHeaders() {

                return new HttpHeaders();
            }
        };
    }

    private static HttpOutputMessage outputMessage(final OutputStream stream) {

        return new HttpOutputMessage() {

            @Override
            public OutputStream getBody() {

                return stream;
            }

            @Override
            public HttpHeaders getHeaders() {

                return new HttpHeaders();
            }
        };
    }
}
