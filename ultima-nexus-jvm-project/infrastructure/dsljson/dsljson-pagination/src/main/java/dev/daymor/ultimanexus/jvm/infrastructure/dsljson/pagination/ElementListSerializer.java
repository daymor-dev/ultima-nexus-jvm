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
import org.jspecify.annotations.Nullable;

/**
 * Shared element-list writer used by the page writers.
 *
 * <p>
 * Resolves each element's writer through the engine at write time so
 * the customizer remains entity- and DTO-agnostic. Elements whose
 * runtime type has no registered writer fall back to a string
 * representation so a missing per-entity writer surfaces as a wire
 * value rather than a server-side exception.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ElementListSerializer {

    private ElementListSerializer() {

        // Not instantiable
    }

    static void write(final JsonWriter writer, final List<?> elements, final DslJson<?> dslJson) {

        writer.writeByte(JsonWriter.ARRAY_START);
        boolean first = true;

        for (final Object element: elements) {

            if (!first) {

                writer.writeByte(JsonWriter.COMMA);
            }
            writeElement(writer, element, dslJson);
            first = false;
        }
        writer.writeByte(JsonWriter.ARRAY_END);
    }

    private static
        void writeElement(final JsonWriter writer, @Nullable final Object element, final DslJson<?> dslJson) {

        if (element == null) {

            writer.writeNull();
            return;
        }
        @SuppressWarnings("unchecked")
        final JsonWriter.WriteObject<Object> elementWriter
            = (JsonWriter.WriteObject<Object>) dslJson.tryFindWriter(element.getClass());

        if (elementWriter != null) {

            elementWriter.write(writer, element);
            return;
        }
        writer.writeString(element.toString());
    }
}
