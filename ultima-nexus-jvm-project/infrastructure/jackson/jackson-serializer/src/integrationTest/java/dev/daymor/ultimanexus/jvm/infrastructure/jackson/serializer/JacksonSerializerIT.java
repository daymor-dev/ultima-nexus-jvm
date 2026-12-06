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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration tests for {@link JacksonSerializer} verifying
 * round-trip serialization with a real Jackson 3
 * {@link JsonMapper} and correct exception mapping for malformed
 * input.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JacksonSerializerIT {

    /** Key used for the name field in test maps. */
    private static final String NAME_KEY = "name";

    /** Test value for the name field. */
    private static final String ACME = "Acme";

    /** Key used for the tags field in test maps. */
    private static final String TAGS_KEY = "tags";

    /** Test tag value: tech. */
    private static final String TECH = "tech";

    /** Test tag value: startup. */
    private static final String STARTUP = "startup";

    /** The serializer under test, backed by a real Jackson 3 {@link JsonMapper}. */
    private JacksonSerializer serializer;

    @BeforeEach
    void setUp() {

        serializer = new JacksonSerializer(JsonMapper.builder().build());
    }

    @Test
    @DisplayName("Should round-trip a string value")
    void shouldRoundTripStringValue() {

        // Arrange
        final String original = "hello world";

        // Act
        final String json = serializer.serialize(original);
        final String result = serializer.deserialize(json, String.class);

        // Assert
        assertThat(result).isEqualTo(original);
    }

    @Test
    @DisplayName("Should round-trip a map with nested structure")
    void shouldRoundTripMapWithNestedStructure() {

        // Arrange
        final Map<String, Object> original = Map.of(NAME_KEY, ACME, TAGS_KEY, List.of(TECH, STARTUP));

        // Act
        final String json = serializer.serialize(original);
        @SuppressWarnings("unchecked")
        final Map<String, Object> result = serializer.deserialize(json, Map.class);

        // Assert
        assertThat(result).containsEntry(NAME_KEY, ACME);
        @SuppressWarnings("unchecked")
        final List<String> tags = (List<String>) result.get(TAGS_KEY);
        assertThat(tags).containsExactly(TECH, STARTUP);
    }

    @Test
    @DisplayName("Should serialize null to JSON null literal")
    void shouldSerializeNullToJsonNullLiteral() {

        // Act
        final String json = serializer.serialize(null);

        // Assert
        assertThat(json).isEqualTo("null");
    }

    @Test
    @DisplayName("Should produce valid JSON from a list")
    void shouldProduceValidJsonFromList() {

        // Arrange
        final List<Integer> original = List.of(1, 2, 3);

        // Act
        final String json = serializer.serialize(original);

        // Assert
        assertThat(json).isEqualTo("[1,2,3]");
    }

    @Test
    @DisplayName("Should throw InvalidInputException for malformed JSON")
    void shouldThrowInvalidInputExceptionForMalformedJson() {

        // Act / Assert
        assertThatThrownBy(() -> serializer.deserialize("{bad", Map.class)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    @DisplayName("Should throw SerializationException for" + " non-serializable type")
    void shouldThrowSerializationExceptionForNonSerializableType() {

        // Act / Assert
        assertThatThrownBy(() -> serializer.serialize(new CyclicObject())).isInstanceOf(SerializationException.class);
    }

    /** Object with a self-reference that causes serialization failure. */
    public static final class CyclicObject {

        /**
         * Returns self to create a serialization cycle.
         *
         * @return This instance, forming a cycle.
         */
        @SuppressWarnings("unused")
        public CyclicObject getSelf() {

            return this;
        }
    }
}
