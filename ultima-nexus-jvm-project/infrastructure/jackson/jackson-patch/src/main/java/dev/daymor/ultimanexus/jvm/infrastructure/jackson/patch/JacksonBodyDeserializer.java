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
import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

/**
 * Jackson-backed implementation of {@link BodyDeserializer}.
 *
 * <p>
 * Delegates to a shared {@link ObjectMapper}, mirroring the
 * pattern used by the rest of the framework's Jackson stack: the
 * mapper is supplied by the application and reused across every
 * Jackson-backed adapter, so customizations (modules, naming
 * strategies, date handling, etc.) reach every code path
 * uniformly.
 * </p>
 *
 * <p>
 * A partial-DTO patch body legitimately omits fields, so the read
 * disables {@link DeserializationFeature#FAIL_ON_NULL_FOR_PRIMITIVES}
 * — on by default in Jackson 3 — which would otherwise reject a body
 * that leaves a primitive-typed field (an {@code int}, a
 * {@code boolean}) out. An omitted primitive takes its zero default
 * on the parsed DTO; the merge then writes that value, which is the
 * documented full-DTO merge semantics. This override is scoped to the
 * read, so the shared mapper's own configuration is untouched.
 * </p>
 *
 * {@snippet :
 *
 * ObjectMapper objectMapper = new ObjectMapper();
 *
 * BodyDeserializer deserializer = new JacksonBodyDeserializer(objectMapper);
 *
 * MergePatch patch = new MergePatchParser(deserializer).parse(httpBody);
 * }
 *
 * @author Malcolm Rozé
 * @see    BodyDeserializer
 * @see    ObjectMapper
 * @since  0.9.0
 */
public final class JacksonBodyDeserializer implements BodyDeserializer {

    /** The Jackson {@link ObjectMapper} used for body deserialization. */
    private final ObjectMapper objectMapper;

    /**
     * Creates a new {@code JacksonBodyDeserializer} backed by the
     * given {@link ObjectMapper}.
     *
     * @param objectMapper The Jackson {@link ObjectMapper} to use
     *                     for body deserialization. Configuration
     *                     applied to this mapper (modules, naming
     *                     strategies, etc.) propagates to every
     *                     PATCH body it parses.
     */
    public JacksonBodyDeserializer(final ObjectMapper objectMapper) {

        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
    }

    @Override
    public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {

        final T value;

        try {

            value = objectMapper.readerFor(type)
                .without(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .readValue(body);
        } catch (final JacksonException e) {

            throw new IOException("Jackson failed to deserialize body as " + type.getSimpleName(), e);
        }

        if (value == null) {

            throw new IOException("Jackson returned null for type " + type.getSimpleName());
        }

        return value;
    }
}
