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

import java.util.List;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.NumberConverter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * {@link JsonWriter.WriteObject} for the framework's
 * {@link CursorPage} record.
 *
 * <p>
 * Emits the same {@code content} / {@code pageRequest} /
 * {@code totalElementsOrNull} triple as
 * {@link OffsetPageWriter} plus a {@code cursors} array — one
 * cursor per row, parallel-indexed with {@code content}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    CursorPage
 * @since  0.9.0
 */
final class CursorPageWriter implements JsonWriter.WriteObject<CursorPage<?>> {

    /** Engine used to dispatch element writes. */
    private final DslJson<?> dslJson;

    /** Delegate for the {@code pageRequest} component. */
    private final PageRequestWriter pageRequestWriter;

    /** Delegate for each {@code cursors[i]} entry. */
    private final KeyValueCursorWriter cursorWriter;

    CursorPageWriter(
        final DslJson<?> dslJson, final PageRequestWriter pageRequestWriter, final KeyValueCursorWriter cursorWriter) {

        this.dslJson = dslJson;
        this.pageRequestWriter = pageRequestWriter;
        this.cursorWriter = cursorWriter;
    }

    @Override
    public void write(final JsonWriter writer, @Nullable final CursorPage<?> value) {

        if (value == null) {

            writer.writeNull();
            return;
        }
        writer.writeByte(JsonWriter.OBJECT_START);
        writer.writeAscii("\"content\":");
        ElementListSerializer.write(writer, value.content(), dslJson);
        writer.writeAscii(",\"cursors\":");
        writeCursors(writer, value.cursors());
        writer.writeAscii(",\"pageRequest\":");
        pageRequestWriter.write(writer, value.pageRequest());
        writer.writeAscii(",\"totalElementsOrNull\":");
        final Long total = value.totalElementsOrNull();

        if (total == null) {

            writer.writeNull();
        } else {

            NumberConverter.serialize(total.longValue(), writer);
        }
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private void writeCursors(final JsonWriter writer, final List<PageRequest.Cursor> cursors) {

        writer.writeByte(JsonWriter.ARRAY_START);
        boolean first = true;

        for (final PageRequest.Cursor cursor: cursors) {

            if (!first) {

                writer.writeByte(JsonWriter.COMMA);
            }
            cursorWriter.write(writer, cursor);
            first = false;
        }
        writer.writeByte(JsonWriter.ARRAY_END);
    }
}
