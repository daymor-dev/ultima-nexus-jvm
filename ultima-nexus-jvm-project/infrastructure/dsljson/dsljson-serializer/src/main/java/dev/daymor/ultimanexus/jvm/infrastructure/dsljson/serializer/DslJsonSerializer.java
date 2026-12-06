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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.runtime.Settings;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;

/**
 * DSL-JSON implementation of the {@link BaseSerializer} that
 * serializes objects to {@code byte[]} and deserializes them back.
 *
 * <p>
 * {@code DslJsonSerializer} wraps a {@link DslJson} instance and
 * provides thread-safe serialization through a
 * {@link ThreadLocal} {@link JsonWriter} cache. It can be
 * customised via {@link DslJsonCustomizer} callbacks.
 * </p>
 *
 * {@snippet :
 *
 * DslJsonSerializer serializer = new DslJsonSerializer();
 *
 * byte[] json = serializer.serialize(company);
 *
 * Company deserialized = serializer.deserialize(json, Company.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseSerializer
 * @since  0.9.0
 */
@Getter
public class DslJsonSerializer implements BaseSerializer<byte[]> {

    /**
     * The {@link DslJson}.
     */
    private final DslJson<Object> dslJson;

    /**
     * The thread-local cache for {@link JsonWriter}.
     */
    private final ThreadLocal<JsonWriter> writerCache;

    /**
     * Default constructor.
     *
     * <p>
     * {@code includeServiceLoader()} loads the converters DSL-JSON's
     * annotation processor generates at compile time; a generated
     * converter takes precedence over runtime analysis, so a type that
     * has one is encoded without reflection. The runtime analyzers stay
     * registered as the fallback for types the processor cannot see —
     * generic and third-party types — which DSL-JSON resolves lazily.
     * </p>
     */
    public DslJsonSerializer() {

        this(new DslJson<>(Settings.<Object>withRuntime().includeServiceLoader()));
    }

    /**
     * Constructor with the given {@link DslJson}.
     *
     * @param dslJson the {@link DslJson}
     */
    public DslJsonSerializer(final DslJson<Object> dslJson) {

        this.dslJson = dslJson;
        writerCache = ThreadLocal.withInitial(dslJson::newWriter);
    }

    @Override
    public byte[] serialize(@Nullable final Object object) {

        try {

            final JsonWriter writer = getWriterCache().get();
            writer.reset();
            getDslJson().serialize(writer, object);
            return writer.toByteArray();
        } catch (final IOException e) {

            throw new SerializationException("Failed to serialize object", e);
        }
    }

    /**
     * Serializes the given object and writes it to the provided
     * {@link OutputStream}.
     *
     * @param  object                 The object to be serialized.
     * @param  os                     The {@link OutputStream} to write the
     *                                serialized data to.
     * @throws SerializationException If serialization fails.
     */
    public void serialize(@Nullable final Object object, final OutputStream os) {

        try {

            getDslJson().serialize(object, os);
        } catch (final IOException e) {

            throw new SerializationException("Failed to serialize object in output stream", e);
        }
    }

    @Override
    @Nullable
    public <T> T deserialize(final byte[] data, final Class<T> type) {

        try (InputStream is = new ByteArrayInputStream(data)) {

            return getDslJson().deserialize(type, is);
        } catch (final IOException e) {

            throw new SerializationException("Failed to deserialize data", e);
        }
    }

    /**
     * Deserializes data to an object of the given generic type, keeping the type arguments the class alone cannot
     * carry.
     *
     * {@snippet :
     *
     * Envelope<Point> body = (Envelope<Point>) serializer.deserialize(bytes, envelopeOfPoint);
     * }
     *
     * @param  data                   the JSON bytes.
     * @param  type                   the full generic type, such as a parameterized {@code Envelope<Point>}.
     * @return                        the value, or {@code null} for a JSON {@code null}.
     * @throws SerializationException when the data cannot be read as {@code type}.
     */
    @Nullable
    public Object deserialize(final byte[] data, final Type type) {

        try (InputStream is = new ByteArrayInputStream(data)) {

            return getDslJson().deserialize(type, is);
        } catch (final IOException e) {

            throw new SerializationException(
                "Failed to deserialize data into " + type.getTypeName() + ": " + e.getMessage(), e);
        }
    }

    /**
     * Deserializes data from the given {@link InputStream} to an object of the
     * specified type.
     *
     * @param  is                     The {@link InputStream} containing the
     *                                data to be
     *                                deserialized.
     * @param  type                   The class type of the object to be
     *                                deserialized.
     * @param  <T>                    The type of object to be deserialized.
     * @return                        The deserialized object.
     * @throws SerializationException If deserialization fails.
     */
    @Nullable
    public <T> T deserialize(final InputStream is, final Class<T> type) {

        try {

            return getDslJson().deserialize(type, is);
        } catch (final IOException e) {

            // Name the type and keep the cause's own message: "failed to deserialize" alone tells a
            // caller nothing about which type had no converter or where the document broke.
            throw new SerializationException(
                "Failed to deserialize input stream into " + type.getName() + ": " + e.getMessage(), e);
        }
    }
}
