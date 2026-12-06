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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Jackson implementation of the {@link BaseSerializer} that serializes
 * objects to {@link String} JSON and deserializes them back.
 *
 * <p>
 * {@code JacksonSerializer} delegates to a provided
 * {@link ObjectMapper}. Deserialization distinguishes between
 * binding errors (thrown as {@link InvalidInputException}) and
 * other processing errors (thrown as {@link SerializationException}).
 * </p>
 *
 * {@snippet :
 *
 * ObjectMapper objectMapper = new ObjectMapper();
 *
 * JacksonSerializer serializer = new JacksonSerializer(objectMapper);
 *
 * String json = serializer.serialize(company);
 *
 * Company deserialized = serializer.deserialize(json, Company.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseSerializer
 * @since  0.9.0
 */
public final class JacksonSerializer implements BaseSerializer<String> {

    /**
     * The Jackson ObjectMapper used for serialization and deserialization.
     */
    private final ObjectMapper objectMapper;

    /**
     * Creates a new {@code JacksonSerializer} with the given
     * {@link ObjectMapper}.
     *
     * @param objectMapper The Jackson {@link ObjectMapper} to use for
     *                     serialization and deserialization operations.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "ObjectMapper is intentionally shared; "
            + "copying would break configuration and impact performance")
    public JacksonSerializer(final ObjectMapper objectMapper) {

        this.objectMapper = objectMapper;
    }

    @Override
    public String serialize(@Nullable final Object object) {

        try {

            return objectMapper.writeValueAsString(object);
        } catch (final JacksonException e) {

            throw new SerializationException("Jackson serialization failed", e);
        }
    }

    @Override
    @Nullable
    public <T> T deserialize(final String data, final Class<T> type) {

        try {

            return objectMapper.readValue(data, type);
        } catch (final DatabindException | StreamReadException e) {

            throw new InvalidInputException("Jackson deserialization failed: Bad or malformed arguments", e);
        } catch (final JacksonException e) {

            throw new SerializationException("Jackson deserialization failed", e);
        }
    }
}
