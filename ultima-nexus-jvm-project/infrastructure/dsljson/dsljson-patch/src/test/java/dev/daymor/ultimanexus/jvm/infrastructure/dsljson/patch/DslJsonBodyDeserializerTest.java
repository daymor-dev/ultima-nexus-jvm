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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.patch;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link DslJsonBodyDeserializer} verifying typed
 * deserialization, null-result rejection, and IO-error
 * propagation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DslJsonBodyDeserializerTest {

    /** Sample JSON object body. */
    private static final byte[] OBJECT_BODY = "{\"name\":\"Acme\"}".getBytes(StandardCharsets.UTF_8);

    /** Sample JSON array body. */
    private static final byte[] ARRAY_BODY = "[1,2,3]".getBytes(StandardCharsets.UTF_8);

    /** A literal {@code null} JSON token. */
    private static final byte[] NULL_BODY = "null".getBytes(StandardCharsets.UTF_8);

    /** Expected element count of {@link #ARRAY_BODY}. */
    private static final int ARRAY_LENGTH = 3;

    /** Deserializer under test, wired with a runtime-introspecting DSL-JSON engine. */
    private final DslJsonBodyDeserializer deserializer
        = new DslJsonBodyDeserializer(new DslJson<>(Settings.withRuntime()));

    @Nested
    class ConstructorTests {

        @Test
        void shouldRejectNullDslJson() {

            assertThatNullPointerException().isThrownBy(() -> new DslJsonBodyDeserializer(null)).withMessage("dslJson");
        }
    }

    @Nested
    class DeserializeTests {

        @Test
        void shouldDeserializeJsonObjectIntoMap() throws IOException {

            final Map<String, Object> result = deserializeAsMap(OBJECT_BODY);

            assertThat(result).containsEntry("name", "Acme");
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
        void shouldPropagateIoExceptionFromMalformedJson() {

            // Arrange — body opens an object then breaks mid-key.
            // DSL-JSON surfaces this as IOException (its checked-
            // exception parse contract); the deserializer must
            // re-throw it unchanged rather than wrapping or
            // swallowing — callers expect to handle a 400-mappable
            // IOException, not a runtime exception.
            final byte[] malformed = "{\"name\":".getBytes(StandardCharsets.UTF_8);

            assertThatExceptionOfType(IOException.class)
                .isThrownBy(() -> deserializer.deserialize(malformed, LinkedHashMap.class));
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> deserializeAsMap(final byte[] body) throws IOException {

            return (Map<String, Object>) deserializer.deserialize(body, LinkedHashMap.class);
        }
    }
}
