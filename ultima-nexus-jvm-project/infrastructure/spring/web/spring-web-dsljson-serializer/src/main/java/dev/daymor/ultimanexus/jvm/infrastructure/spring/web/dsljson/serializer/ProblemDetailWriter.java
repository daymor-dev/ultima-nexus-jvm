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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import java.lang.reflect.Array;
import java.net.URI;
import java.util.Map;

import com.dslplatform.json.BinaryConverter;
import com.dslplatform.json.BoolConverter;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.NumberConverter;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ProblemDetail;

/**
 * DSL-JSON writer that serializes a Spring {@link ProblemDetail}
 * into its RFC 9457 JSON representation.
 *
 * <p>
 * The writer emits the standard problem-detail fields ({@code type},
 * {@code title}, {@code status}, {@code detail}, {@code instance})
 * and any additional properties attached to the
 * {@link ProblemDetail}. Register this writer via
 * {@link ProblemDetailDslJsonCustomizer} or directly on a
 * {@code DslJson} instance.
 * </p>
 *
 * {@snippet :
 * DslJson<Object> dslJson = new DslJson<>();
 * dslJson.registerWriter(ProblemDetail.class, new ProblemDetailWriter());
 *
 * ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
 * problem.setTitle("Resource not found");
 * ByteArrayOutputStream output = new ByteArrayOutputStream();
 * dslJson.serialize(problem, output);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ProblemDetailWriter implements JsonWriter.WriteObject<ProblemDetail> {

    @Override
    public void write(final JsonWriter writer, @Nullable final ProblemDetail value) {

        if (value == null) {

            writer.writeNull();
            return;
        }

        // Every member of a ProblemDetail is optional except `status`, so a separator is written
        // before a member only once something precedes it. Emitting one unconditionally produced
        // `{,"title":...}` whenever `type` was absent — which is the common case, since Spring omits
        // the default `about:blank` — and the client saw malformed JSON instead of the real error.
        writer.writeByte(JsonWriter.OBJECT_START);

        boolean written = writeUriField(writer, "type", value.getType(), false);
        written = writeOptionalField(writer, "title", value.getTitle(), written);
        written = writeStatusField(writer, value.getStatus(), written);
        written = writeOptionalField(writer, "detail", value.getDetail(), written);
        written = writeUriField(writer, "instance", value.getInstance(), written);
        writePropertiesFields(writer, value.getProperties(), written);

        writer.writeByte(JsonWriter.OBJECT_END);
    }

    /**
     * Writes the separator preceding a member when one is needed.
     *
     * @param writer  the JSON writer.
     * @param written whether a member has already been written.
     */
    private static void writeSeparator(final JsonWriter writer, final boolean written) {

        if (written) {

            writer.writeByte(JsonWriter.COMMA);
        }
    }

    private static boolean writeUriField(
        final JsonWriter writer, final String name, @Nullable final URI value, final boolean written) {

        if (value == null || value.toString().isEmpty()) {

            return written;
        }
        writeSeparator(writer, written);
        writer.writeString(name);
        writer.writeByte(JsonWriter.SEMI);
        writer.writeString(value.toString());
        return true;
    }

    private static boolean writeOptionalField(
        final JsonWriter writer, final String name, @Nullable final String value, final boolean written) {

        if (value == null || value.isEmpty()) {

            return written;
        }
        writeSeparator(writer, written);
        writer.writeString(name);
        writer.writeByte(JsonWriter.SEMI);
        writer.writeString(value);
        return true;
    }

    private static boolean writeStatusField(final JsonWriter writer, final int status, final boolean written) {

        if (status == 0) {

            return written;
        }
        writeSeparator(writer, written);
        writer.writeString("status");
        writer.writeByte(JsonWriter.SEMI);
        NumberConverter.serialize(status, writer);
        return true;
    }

    private void writePropertiesFields(
        final JsonWriter writer, @Nullable final Map<String, Object> properties, final boolean alreadyWritten) {

        if (properties == null || properties.isEmpty()) {

            return;
        }
        boolean written = alreadyWritten;

        for (final Map.Entry<String, Object> entry: properties.entrySet()) {

            if (isNotEmpty(entry.getValue())) {

                writeSeparator(writer, written);
                writer.writeString(entry.getKey());
                writer.writeByte(JsonWriter.SEMI);
                writeValue(writer, entry.getValue());
                written = true;
            }
        }
    }

    private static boolean isNotEmpty(@Nullable final Object value) {

        if (value == null) {

            return false;
        }

        boolean isEmpty = false;

        if (value instanceof String) {

            isEmpty = ((String) value).isEmpty();
        }

        if (value instanceof Map) {

            isEmpty = ((Map<?, ?>) value).isEmpty();
        }

        if (value instanceof Iterable) {

            isEmpty = !((Iterable<?>) value).iterator().hasNext();
        }

        if (value.getClass().isArray()) {

            isEmpty = Array.getLength(value) == 0;
        }
        return !isEmpty;
    }

    private void writeValue(final JsonWriter writer, @Nullable final Object value) {

        switch (value) {

            case null -> writer.writeNull();
            case final Integer integer -> NumberConverter.serialize(integer, writer);
            case final Long longValue -> NumberConverter.serialize(longValue, writer);
            case final Double doubleValue -> NumberConverter.serialize(doubleValue, writer);
            case final Float floatValue -> NumberConverter.serialize(floatValue, writer);
            case final Boolean bool -> BoolConverter.serialize(bool, writer);
            case final byte[] bytes -> BinaryConverter.serialize(bytes, writer);
            case final Map<?, ?> map -> writeMap(writer, map);
            case final Iterable<?> iterable -> writeArray(writer, iterable);
            default -> writer.writeString(value.toString());
        }
    }

    private void writeMap(final JsonWriter writer, final Map<?, ?> map) {

        writer.writeByte(JsonWriter.OBJECT_START);
        boolean first = true;

        for (final Map.Entry<?, ?> entry: map.entrySet()) {

            if (!first) {

                writer.writeByte(JsonWriter.COMMA);
            }
            writer.writeString(String.valueOf(entry.getKey()));
            writer.writeByte(JsonWriter.SEMI);
            writeValue(writer, entry.getValue());
            first = false;
        }
        writer.writeByte(JsonWriter.OBJECT_END);
    }

    private void writeArray(final JsonWriter writer, final Iterable<?> iterable) {

        writer.writeByte(JsonWriter.ARRAY_START);
        boolean first = true;

        for (final Object item: iterable) {

            if (!first) {

                writer.writeByte(JsonWriter.COMMA);
            }
            writeValue(writer, item);
            first = false;
        }
        writer.writeByte(JsonWriter.ARRAY_END);
    }
}
