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

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CursorJacksonSerializer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CursorJacksonSerializerTest {

    /** Property key for the first keyset entry. */
    private static final String NAME_KEY = "name";

    /** Property key for the tiebreaker keyset entry. */
    private static final String ID_KEY = "id";

    /** Tiebreaker id value for the first scenario. */
    private static final long FIRST_ID = 42L;

    /** Tiebreaker id value for the round-trip scenario. */
    private static final long SECOND_ID = 7L;

    /** The encoder shared by the serializer under test and the round-trip assertion. */
    private CursorEncoder encoder;

    /** Object mapper wired with the cursor serializer module. */
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {

        encoder = new Base64CursorEncoder();
        final SimpleModule module = new SimpleModule("CursorTest");
        module.addSerializer(PageRequest.Cursor.class, new CursorJacksonSerializer(encoder));
        objectMapper = JsonMapper.builder().addModule(module).build();
    }

    @Test
    void shouldEmitKeysetAndTokenWhenSerializingCursor() {

        // Arrange
        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put(NAME_KEY, "Acme");
        keyset.put(ID_KEY, FIRST_ID);
        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(keyset);

        // Act
        final String json = objectMapper.writeValueAsString(cursor);

        // Assert
        assertThat(json).contains("\"keyset\"").contains("\"Acme\"").contains("\"token\"");
    }

    @Test
    void shouldEmitTokenThatDecodesBackToTheSameKeysetWhenSerializingCursor() {

        // Arrange
        final Map<String, Object> keyset = new LinkedHashMap<>();
        keyset.put(NAME_KEY, "Globex");
        keyset.put(ID_KEY, SECOND_ID);
        final PageRequest.Cursor cursor = PageRequest.Cursor.forKeyset(keyset);
        final String expectedToken = encoder.encode(cursor);

        // Act
        final String json = objectMapper.writeValueAsString(cursor);

        // Assert
        assertThat(json).contains("\"token\":\"" + expectedToken + '"');
        assertThat(encoder.decode(expectedToken).keyset()).containsExactlyEntriesOf(keyset);
    }
}
