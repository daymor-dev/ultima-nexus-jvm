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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DslJsonSerializer} serialization and
 * deserialization operations using DSL-JSON.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonSerializerTest {

    /** Test string value used across tests. */
    private static final String TEST_VALUE = "hello";

    /** Invalid JSON string used to trigger deserialization failures. */
    private static final String INVALID_JSON = "{invalid";

    /** The serializer under test. */
    private DslJsonSerializer serializer;

    @BeforeEach
    void setUp() {

        serializer = new DslJsonSerializer();
    }

    @Nested
    class SerializeToByteArrayTests {

        @Test
        void shouldSerializeStringToByteArray() {

            // Act
            final byte[] result = serializer.serialize(TEST_VALUE);

            // Assert
            assertThat(result).isNotEmpty();
            final String json = new String(result, StandardCharsets.UTF_8);
            assertThat(json).contains(TEST_VALUE);
        }

        @Test
        void shouldSerializeNullToByteArray() {

            // Act
            final byte[] result = serializer.serialize(null);

            // Assert
            final String json = new String(result, StandardCharsets.UTF_8);
            assertThat(json).isEqualTo("null");
        }
    }

    @Nested
    class SerializeToOutputStreamTests {

        @Test
        void shouldSerializeStringToOutputStream() {

            // Arrange
            final ByteArrayOutputStream os = new ByteArrayOutputStream();

            // Act
            serializer.serialize(TEST_VALUE, os);

            // Assert
            final String json = os.toString(StandardCharsets.UTF_8);
            assertThat(json).contains(TEST_VALUE);
        }
    }

    @Nested
    class DeserializeFromByteArrayTests {

        @Test
        void shouldDeserializeByteArrayToString() {

            // Arrange
            final byte[] data = serializer.serialize(TEST_VALUE);

            // Act
            final String result = serializer.deserialize(data, String.class);

            // Assert
            assertThat(result).isEqualTo(TEST_VALUE);
        }

        @Test
        void shouldThrowSerializationExceptionWhenDeserializeFails() {

            // Arrange
            final byte[] invalidData = INVALID_JSON.getBytes(StandardCharsets.UTF_8);

            // Act / Assert
            assertThatThrownBy(() -> serializer.deserialize(invalidData, String.class))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("Failed to deserialize data");
        }
    }

    @Nested
    class DeserializeFromInputStreamTests {

        @Test
        void shouldDeserializeInputStreamToString() {

            // Arrange
            final byte[] data = serializer.serialize(TEST_VALUE);
            final InputStream is = new ByteArrayInputStream(data);

            // Act
            final String result = serializer.deserialize(is, String.class);

            // Assert
            assertThat(result).isEqualTo(TEST_VALUE);
        }

        @Test
        void shouldThrowSerializationExceptionWhenInputStreamFails() {

            // Arrange
            final byte[] invalidData = INVALID_JSON.getBytes(StandardCharsets.UTF_8);
            final InputStream is = new ByteArrayInputStream(invalidData);

            // Act / Assert
            assertThatThrownBy(() -> serializer.deserialize(is, String.class))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("Failed to deserialize input stream");
        }
    }
}
