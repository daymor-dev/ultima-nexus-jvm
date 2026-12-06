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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.patch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link JacksonBodyDeserializer} verifying typed
 * deserialization, null-result rejection, and IO-error
 * propagation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JacksonBodyDeserializerTest {

    /** Sample value reused across bodies. */
    private static final String ACME = "Acme";

    /** Sample JSON object body. */
    private static final byte[] OBJECT_BODY = ("{\"name\":\"" + ACME + "\"}").getBytes(StandardCharsets.UTF_8);

    /** Sample JSON array body. */
    private static final byte[] ARRAY_BODY = "[1,2,3]".getBytes(StandardCharsets.UTF_8);

    /** A literal {@code null} JSON token. */
    private static final byte[] NULL_BODY = "null".getBytes(StandardCharsets.UTF_8);

    /** Malformed JSON. */
    private static final byte[] MALFORMED_BODY = "{not-valid".getBytes(StandardCharsets.UTF_8);

    /** A partial record body that omits the primitive component. */
    private static final byte[] PARTIAL_RECORD_BODY
        = ("{\"reference\":\"" + ACME + "\"}").getBytes(StandardCharsets.UTF_8);

    /** Expected element count of {@link #ARRAY_BODY}. */
    private static final int ARRAY_LENGTH = 3;

    /** Deserializer under test, wired with a vanilla Jackson 3 {@link JsonMapper}. */
    private final JacksonBodyDeserializer deserializer = new JacksonBodyDeserializer(JsonMapper.builder().build());

    @Nested
    class ConstructorTests {

        @Test
        void shouldRejectNullObjectMapper() {

            assertThatNullPointerException().isThrownBy(() -> new JacksonBodyDeserializer(null))
                .withMessage("objectMapper");
        }
    }

    @Nested
    class DeserializeTests {

        @Test
        void shouldDeserializeJsonObjectIntoMap() throws IOException {

            final Map<String, Object> result = deserializeAsMap(OBJECT_BODY);

            assertThat(result).containsEntry("name", ACME);
        }

        @Test
        void shouldDeserializeJsonArrayIntoList() throws IOException {

            final List<?> result = deserializer.deserialize(ARRAY_BODY, List.class);

            assertThat(result).hasSize(ARRAY_LENGTH);
        }

        @Test
        void shouldRejectNullJsonToken() {

            assertThatExceptionOfType(IOException.class)
                .isThrownBy(() -> deserializer.deserialize(NULL_BODY, LinkedHashMap.class))
                .withMessageContaining("returned null");
        }

        @Test
        void shouldPropagateMalformedJsonAsIoException() {

            assertThatExceptionOfType(IOException.class)
                .isThrownBy(() -> deserializer.deserialize(MALFORMED_BODY, LinkedHashMap.class));
        }

        @Test
        void shouldDefaultOmittedPrimitiveWhenPartialBodyLeavesItOut() throws IOException {

            final RecordWithPrimitive result = deserializer.deserialize(PARTIAL_RECORD_BODY, RecordWithPrimitive.class);

            assertThat(result.reference()).isEqualTo(ACME);
            assertThat(result.quantity()).isZero();
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> deserializeAsMap(final byte[] body) throws IOException {

            return (Map<String, Object>) deserializer.deserialize(body, LinkedHashMap.class);
        }
    }

    /**
     * A record with a primitive component, standing in for a
     * generated partial-DTO record whose patch body omits a
     * primitive-typed field.
     *
     * @param  reference the object field.
     * @param  quantity  the primitive field a partial body may omit.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    record RecordWithPrimitive(String reference, int quantity) {}
}
