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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;

/**
 * The {@link HistoryStateCodec} binding over the application's Jackson
 * {@code ObjectMapper}.
 *
 * <p>
 * Reusing the mapper the application already configured means a recorded
 * revision serializes a value exactly as the application's API does — the
 * same date format, the same naming strategy — so a trail reads
 * consistently with the entity it describes. Decoding targets an ordered
 * map so a rendered revision lists fields in the order they were
 * recorded.
 * </p>
 *
 * {@snippet :
 *
 * HistoryStateCodec codec = new JacksonHistoryStateCodec(objectMapper);
 *
 * String document = codec.encode(Map.of("reference", "ORD-1002"));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryStateCodec
 * @since  0.9.0
 */
public class JacksonHistoryStateCodec implements HistoryStateCodec {

    /**
     * The decoded shape. Jackson materialises a JSON object into an order-preserving map, and
     * {@link HistoryRecord} re-wraps it in a {@code LinkedHashMap}, so a rendered revision keeps
     * the field order it was recorded in.
     */
    private static final TypeReference<Map<String, @Nullable Object>> STATE_TYPE = new TypeReference<>() {

        // The decoded shape is fully described by the type argument.
    };

    /** The application's configured mapper. */
    private final ObjectMapper objectMapper;

    /**
     * Creates a codec over the given mapper.
     *
     * @param objectMapper the application's mapper, never {@code null}.
     */
    public JacksonHistoryStateCodec(final ObjectMapper objectMapper) {

        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    @Override
    public String encode(final Map<String, @Nullable Object> state) {

        Objects.requireNonNull(state, "state");

        try {

            return objectMapper.writeValueAsString(state);
        } catch (final JacksonException failure) {

            throw new IllegalStateException("Failed to encode the recorded history state", failure);
        }
    }

    @Override
    public Map<String, @Nullable Object> decode(final String document) {

        Objects.requireNonNull(document, "document");

        try {

            return objectMapper.readValue(document, STATE_TYPE);
        } catch (final JacksonException failure) {

            throw new IllegalStateException("Failed to decode a recorded history state", failure);
        }
    }
}
