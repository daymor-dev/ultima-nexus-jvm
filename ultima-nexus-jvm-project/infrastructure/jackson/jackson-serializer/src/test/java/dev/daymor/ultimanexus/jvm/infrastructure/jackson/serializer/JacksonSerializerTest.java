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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link JacksonSerializer} serialization and
 * deserialization operations.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JacksonSerializerTest {

    /** JSON string used for testing. */
    private static final String JSON = "{\"name\":\"test\"}";

    /** Test value used across tests. */
    private static final String TEST_VALUE = "test";

    /** Failure message used for exception testing. */
    private static final String FAIL_MESSAGE = "fail";

    /** The mocked Jackson ObjectMapper. */
    @Mock
    private ObjectMapper objectMapper;

    /** The serializer under test. */
    private JacksonSerializer serializer;

    @BeforeEach
    void setUp() {

        serializer = new JacksonSerializer(objectMapper);
    }

    @Nested
    class SerializeTests {

        @Test
        void shouldSerializeObjectWhenValid() {

            // Arrange
            final Object object = TEST_VALUE;
            given(objectMapper.writeValueAsString(object)).willReturn(JSON);

            // Act
            final String result = serializer.serialize(object);

            // Assert
            assertThat(result).isEqualTo(JSON);
        }

        @Test
        void shouldThrowSerializationExceptionWhenSerializationFails() {

            // Arrange
            final Object object = TEST_VALUE;
            given(objectMapper.writeValueAsString(object)).willThrow(new StubJacksonException(FAIL_MESSAGE));

            // Act / Assert
            assertThatThrownBy(() -> serializer.serialize(object)).isInstanceOf(SerializationException.class)
                .hasMessageContaining("Jackson serialization failed");
        }
    }

    @Nested
    class DeserializeTests {

        @Test
        void shouldDeserializeWhenValidJson() {

            // Arrange
            given(objectMapper.readValue(JSON, String.class)).willReturn(TEST_VALUE);

            // Act
            final String result = serializer.deserialize(JSON, String.class);

            // Assert
            assertThat(result).isEqualTo(TEST_VALUE);
        }

        @Test
        void shouldThrowInvalidInputWhenDatabindFails() {

            // Arrange
            given(objectMapper.readValue(JSON, String.class)).willThrow(mock(DatabindException.class));

            // Act / Assert
            assertThatThrownBy(() -> serializer.deserialize(JSON, String.class))
                .isInstanceOf(InvalidInputException.class)
                .hasMessageContaining("Bad or malformed arguments");
        }

        @Test
        void shouldThrowSerializationExceptionWhenProcessingFails() {

            // Arrange
            given(objectMapper.readValue(JSON, String.class)).willThrow(new StubJacksonException(FAIL_MESSAGE));

            // Act / Assert
            assertThatThrownBy(() -> serializer.deserialize(JSON, String.class))
                .isInstanceOf(SerializationException.class)
                .hasMessageContaining("Jackson deserialization failed");
        }
    }

    /**
     * Concrete subclass of {@link JacksonException} for testing,
     * since {@link JacksonException} has only protected constructors.
     */
    private static final class StubJacksonException extends JacksonException {

        private static final long serialVersionUID = 1L;

        StubJacksonException(final String msg) {

            super(msg);
        }
    }
}
