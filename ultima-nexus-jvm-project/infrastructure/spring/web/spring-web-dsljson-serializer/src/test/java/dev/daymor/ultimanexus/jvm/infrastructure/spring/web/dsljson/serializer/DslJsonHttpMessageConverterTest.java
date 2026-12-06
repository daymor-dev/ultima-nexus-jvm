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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpOutputMessage;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.converter.HttpMessageNotWritableException;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link DslJsonHttpMessageConverter} HTTP message reading
 * and writing using DSL-JSON serialization.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class DslJsonHttpMessageConverterTest {

    /** Test string value. */
    private static final String TEST_VALUE = "test-value";

    /** Error message used for serialization exception stubs. */
    private static final String FAIL_MESSAGE = "fail";

    /** The mocked DslJsonSerializer. */
    @Mock
    private DslJsonSerializer mockSerializer;

    /** The mocked HTTP input message. */
    @Mock
    private HttpInputMessage inputMessage;

    /** The mocked HTTP output message. */
    @Mock
    private HttpOutputMessage outputMessage;

    /** The converter under test. */
    private DslJsonHttpMessageConverter converter;

    @BeforeEach
    void setUp() {

        converter = new DslJsonHttpMessageConverter(mockSerializer);
    }

    @Nested
    class SupportsTests {

        @Test
        void shouldSupportArbitraryObjectTypes() {

            // Act / Assert
            assertThat(converter.supports(Object.class)).isTrue();
        }

        @Test
        void shouldRefuseStringToYieldToDefaultStringConverter() {

            // A String body holds a pre-rendered JSON document. Encoding it would emit a quoted,
            // escaped JSON string and the receiver would parse a string where an object was meant.

            // Act / Assert
            assertThat(converter.supports(String.class)).isFalse();
            assertThat(converter.supports(CharSequence.class)).isFalse();
        }

        @Test
        void shouldRefuseByteArrayToYieldToDefaultByteArrayConverter() {

            assertThat(converter.supports(byte[].class)).isFalse();
        }

        @Test
        void shouldRefuseInputStreamSubtypes() {

            assertThat(converter.supports(InputStream.class)).isFalse();
            assertThat(converter.supports(ByteArrayInputStream.class)).isFalse();
        }

        @Test
        void shouldRefuseSpringResourceSubtypes() {

            assertThat(converter.supports(Resource.class)).isFalse();
            assertThat(converter.supports(ByteArrayResource.class)).isFalse();
        }
    }

    @Nested
    class ReadInternalTests {

        @Test
        void shouldReadObjectFromInputMessage() throws IOException {

            // Arrange
            final InputStream body = new ByteArrayInputStream(new byte[0]);
            given(inputMessage.getBody()).willReturn(body);
            given(mockSerializer.deserialize(body, String.class)).willReturn(TEST_VALUE);

            // Act
            final Object result = converter.readInternal(String.class, inputMessage);

            // Assert
            assertThat(result).isEqualTo(TEST_VALUE);
        }

        @Test
        void shouldThrowNotReadableWhenDeserializationReturnsNull() throws IOException {

            // Arrange
            final InputStream body = new ByteArrayInputStream(new byte[0]);
            given(inputMessage.getBody()).willReturn(body);
            given(mockSerializer.deserialize(body, String.class)).willReturn(null);

            // Act / Assert
            assertThatThrownBy(() -> converter.readInternal(String.class, inputMessage))
                .isInstanceOf(HttpMessageNotReadableException.class)
                .hasMessageContaining("null");
        }

        @Test
        void shouldThrowNotReadableWhenSerializationExceptionOccurs() throws IOException {

            // Arrange
            final InputStream body = new ByteArrayInputStream(new byte[0]);
            given(inputMessage.getBody()).willReturn(body);
            given(mockSerializer.deserialize(body, String.class)).willThrow(new SerializationException(FAIL_MESSAGE));

            // Act / Assert
            assertThatThrownBy(() -> converter.readInternal(String.class, inputMessage))
                .isInstanceOf(HttpMessageNotReadableException.class)
                .hasMessageContaining("Could not deserialize JSON");
        }
    }

    @Nested
    class WriteInternalTests {

        @Test
        void shouldWriteObjectToOutputMessage() throws IOException {

            // Arrange
            final ByteArrayOutputStream body = new ByteArrayOutputStream();
            given(outputMessage.getBody()).willReturn(body);

            // Act / Assert
            assertThatCode(() -> converter.writeInternal(TEST_VALUE, outputMessage)).doesNotThrowAnyException();
            then(mockSerializer).should().serialize(TEST_VALUE, body);
        }

        @Test
        void shouldThrowNotWritableWhenSerializationExceptionOccurs() throws IOException {

            // Arrange
            final ByteArrayOutputStream body = new ByteArrayOutputStream();
            given(outputMessage.getBody()).willReturn(body);
            willThrow(new SerializationException(FAIL_MESSAGE)).given(mockSerializer).serialize(TEST_VALUE, body);

            // Act / Assert
            assertThatThrownBy(() -> converter.writeInternal(TEST_VALUE, outputMessage))
                .isInstanceOf(HttpMessageNotWritableException.class)
                .hasMessageContaining("Could not serialize object");
        }
    }
}
