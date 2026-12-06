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

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.NumberConverter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;

/**
 * {@link JsonWriter.WriteObject} for the framework's
 * {@link OffsetPage} record.
 *
 * <p>
 * The writer emits a JSON object with three properties:
 * </p>
 * <ul>
 * <li>{@code content} — the page content as a JSON array; element
 * writers are resolved through the engine per element so any
 * runtime type the engine knows about serialises correctly.</li>
 * <li>{@code pageRequest} — the originating
 * {@code PageRequest} via the
 * {@link PageRequestWriter} delegate.</li>
 * <li>{@code totalElementsOrNull} — the total-element count, or
 * {@code null} when totals were not requested.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @see    OffsetPage
 * @since  0.9.0
 */
final class OffsetPageWriter implements JsonWriter.WriteObject<OffsetPage<?>> {

    /** Engine used to dispatch element writes. */
    private final DslJson<?> dslJson;

    /** Delegate for the {@code pageRequest} component. */
    private final PageRequestWriter pageRequestWriter;

    OffsetPageWriter(final DslJson<?> dslJson, final PageRequestWriter pageRequestWriter) {

        this.dslJson = dslJson;
        this.pageRequestWriter = pageRequestWriter;
    }

    @Override
    public void write(final JsonWriter writer, @Nullable final OffsetPage<?> value) {

        if (value == null) {

            writer.writeNull();
            return;
        }
        writer.writeByte(JsonWriter.OBJECT_START);
        writer.writeAscii("\"content\":");
        ElementListSerializer.write(writer, value.content(), dslJson);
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
}
