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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.pagination;

import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonWriter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.KeyValueCursor;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * {@link JsonWriter.WriteObject} for cursor records, currently the
 * concrete {@link KeyValueCursor} that exposes a {@code keyset} map.
 *
 * <p>
 * Each cursor is written as a JSON object with two members: the
 * {@code keyset} (the raw, human-readable boundary values) and an
 * opaque {@code token} — the {@code keyset} encoded by the
 * configured {@link CursorEncoder} into the exact string a client
 * re-submits as {@code ?after=} / {@code ?before=}. Emitting the
 * token means a REST client paginates by echoing it back verbatim,
 * never re-encoding the keyset itself.
 * </p>
 *
 * <p>
 * The {@code keyset} entries are written via the engine's own
 * dispatcher so values whose runtime types DSL-JSON already knows
 * (Strings, numbers, booleans, UUIDs, dates, etc.) serialise
 * correctly without bespoke handling here.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class KeyValueCursorWriter implements JsonWriter.WriteObject<PageRequest.Cursor> {

    /** Engine used to dispatch keyset value writes. */
    private final DslJson<?> dslJson;

    /** Encoder turning the cursor keyset into the opaque wire token. */
    private final CursorEncoder cursorEncoder;

    KeyValueCursorWriter(final DslJson<?> dslJson, final CursorEncoder cursorEncoder) {

        this.dslJson = dslJson;
        this.cursorEncoder = cursorEncoder;
    }

    @Override
    public void write(final JsonWriter writer, final PageRequest.@Nullable Cursor value) {

        if (value == null) {

            writer.writeNull();
            return;
        }

        if (!(value instanceof final KeyValueCursor keyValue)) {

            writer.writeNull();
            return;
        }
        writer.writeByte(JsonWriter.OBJECT_START);
        writer.writeAscii("\"keyset\":");
        writeKeyset(writer, keyValue.keyset());
        writer.writeByte(JsonWriter.COMMA);
        writer.writeAscii("\"token\":");
        writer.writeString(cursorEncoder.encode(keyValue));
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private void writeKeyset(final JsonWriter writer, final Map<String, Object> keyset) {

        writer.writeByte(JsonWriter.OBJECT_START);
        boolean first = true;

        for (final Map.Entry<String, Object> entry: keyset.entrySet()) {

            if (!first) {

                writer.writeByte(JsonWriter.COMMA);
            }
            writer.writeString(entry.getKey());
            writer.writeByte(JsonWriter.SEMI);
            writeValue(writer, entry.getValue());
            first = false;
        }
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private void writeValue(final JsonWriter writer, @Nullable final Object value) {

        if (value == null) {

            writer.writeNull();
            return;
        }
        @SuppressWarnings("unchecked")
        final JsonWriter.WriteObject<Object> elementWriter
            = (JsonWriter.WriteObject<Object>) dslJson.tryFindWriter(value.getClass());

        if (elementWriter != null) {

            elementWriter.write(writer, value);
            return;
        }
        writer.writeString(value.toString());
    }
}
