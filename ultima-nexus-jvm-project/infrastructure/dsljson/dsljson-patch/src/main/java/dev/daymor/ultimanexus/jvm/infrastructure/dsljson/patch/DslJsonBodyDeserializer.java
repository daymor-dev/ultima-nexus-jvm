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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.patch;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

import com.dslplatform.json.DslJson;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

/**
 * DSL-JSON-backed implementation of {@link BodyDeserializer}.
 *
 * <p>
 * Delegates to a shared {@link DslJson} engine. The application
 * is responsible for ensuring that every type passed to
 * {@link #deserialize(byte[], Class)} either has a registered
 * DSL-JSON descriptor (compile-time generated or annotation-based)
 * or is reachable through DSL-JSON's runtime introspection
 * settings — same constraint as every other place the framework
 * uses DSL-JSON.
 * </p>
 *
 * {@snippet :
 *
 * DslJson<Object> dslJson = new DslJson<>(Settings.withRuntime());
 *
 * BodyDeserializer deserializer = new DslJsonBodyDeserializer(dslJson);
 *
 * MergePatch patch = new MergePatchParser(deserializer).parse(httpBody);
 * }
 *
 * @author Malcolm Rozé
 * @see    BodyDeserializer
 * @see    DslJson
 * @since  0.9.0
 */
public final class DslJsonBodyDeserializer implements BodyDeserializer {

    /** The DSL-JSON engine used for body deserialization. */
    private final DslJson<Object> dslJson;

    /**
     * Creates a new {@code DslJsonBodyDeserializer} backed by the
     * given {@link DslJson} engine.
     *
     * @param dslJson The {@link DslJson} engine to use for body
     *                deserialization. Configuration applied to
     *                this engine (custom converters, runtime
     *                settings, etc.) propagates to every PATCH
     *                body it parses.
     */
    public DslJsonBodyDeserializer(final DslJson<Object> dslJson) {

        this.dslJson = Objects.requireNonNull(dslJson, "dslJson");
    }

    @Override
    public <T> T deserialize(final byte[] body, final Class<T> type) throws IOException {

        try (InputStream input = new ByteArrayInputStream(body)) {

            final T value = dslJson.deserialize(type, input);

            if (value == null) {

                throw new IOException("DSL-JSON returned null for type " + type.getSimpleName());
            }

            return value;
        }
    }
}
