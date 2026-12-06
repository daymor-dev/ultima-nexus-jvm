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

import java.util.Map;

import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ser.std.StdSerializer;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * Jackson {@link tools.jackson.databind.ValueSerializer} for
 * {@link PageRequest.Cursor} that writes both the raw {@code keyset}
 * and an opaque {@code token}.
 *
 * <p>
 * The {@code token} is the {@code keyset} run through the configured
 * {@link CursorEncoder} — the exact string a client re-submits as
 * {@code ?after=} / {@code ?before=}. Emitting it means a REST client
 * paginates by echoing the token back verbatim and never re-encodes
 * the keyset itself; the {@code keyset} stays in the body for human
 * inspection and debugging.
 * </p>
 *
 * {@snippet :
 *
 * SimpleModule module = new SimpleModule("UltimaNexusCursor");
 * module.addSerializer(PageRequest.Cursor.class, new CursorJacksonSerializer(new Base64CursorEncoder()));
 * builder.addModule(module);
 * }
 *
 * @author Malcolm Rozé
 * @see    CursorEncoder
 * @since  0.9.0
 */
public final class CursorJacksonSerializer extends StdSerializer<PageRequest.Cursor> {

    /** Encoder turning the cursor keyset into the opaque wire token. */
    private final transient CursorEncoder cursorEncoder;

    /**
     * Creates a serializer backed by the given encoder.
     *
     * @param cursorEncoder The encoder producing the opaque token.
     */
    public CursorJacksonSerializer(final CursorEncoder cursorEncoder) {

        super(PageRequest.Cursor.class);
        this.cursorEncoder = cursorEncoder;
    }

    @Override
    public void serialize(
        final PageRequest.Cursor value, final JsonGenerator generator, final SerializationContext context) {

        generator.writeStartObject();
        generator.writeName("keyset");
        generator.writeStartObject();

        for (final Map.Entry<String, Object> entry: value.keyset().entrySet()) {

            generator.writePOJOProperty(entry.getKey(), entry.getValue());
        }
        generator.writeEndObject();
        generator.writeStringProperty("token", cursorEncoder.encode(value));
        generator.writeEndObject();
    }
}
