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

import com.dslplatform.json.BoolConverter;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.NumberConverter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

/**
 * {@link JsonWriter.WriteObject} for {@link PageRequest} and its
 * concrete record subtypes.
 *
 * <p>
 * Emits a flat object with {@code page}, {@code size}, and
 * {@code requestTotal} for every page-request shape. Cursor-mode
 * requests additionally emit {@code mode}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PageRequestWriter implements JsonWriter.WriteObject<PageRequest> {

    @Override
    public void write(final JsonWriter writer, @Nullable final PageRequest value) {

        if (value == null) {

            writer.writeNull();
            return;
        }
        writer.writeByte(JsonWriter.OBJECT_START);
        writer.writeAscii("\"page\":");
        NumberConverter.serialize(value.page(), writer);
        writer.writeAscii(",\"size\":");
        NumberConverter.serialize(value.size(), writer);
        writer.writeAscii(",\"requestTotal\":");
        BoolConverter.serialize(value.requestTotal(), writer);
        writeCursorAttributes(writer, value);
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private static void writeCursorAttributes(final JsonWriter writer, final PageRequest value) {

        if (value instanceof final CursorPageRequest cursor) {

            writer.writeAscii(",\"mode\":");
            writer.writeString(cursor.mode().name());
        }
    }
}
