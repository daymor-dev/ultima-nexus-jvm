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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.security;

import java.io.IOException;
import java.util.Map;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.ObjectConverter;

import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

/**
 * {@link JsonReader.ReadObject} wrapper that rejects request bodies
 * carrying a restricted field when the current principal lacks the
 * required role.
 *
 * <p>
 * Holds a reference to the runtime {@link JsonReader.ReadObject}
 * DSL-JSON built for the wrapped DTO type. On each call the wrapper
 * materialises the incoming JSON into a
 * {@code Map<String, Object>}, scans for restricted-and-
 * write-gated keys present in the body, and throws
 * {@link RestrictedFieldWriteException} (HTTP 403 via the framework's
 * web-exception handler) when any unauthorised key is encountered.
 * On success the wrapper re-emits the surviving keys as JSON and
 * hands the resulting reader to the delegate to produce the DTO
 * instance.
 * </p>
 *
 * @param  <T> the DTO type
 * @author     Malcolm Rozé
 * @see        RestrictedFieldDslJsonCustomizer
 * @see        SecurityContextAccessor
 * @since      0.9.0
 */
final class RestrictedFieldReadObject<T> implements JsonReader.ReadObject<T> {

    /** Engine reused for the scratch writer + replay reader. */
    private final DslJson<?> dslJson;

    /** Runtime reader DSL-JSON built for the wrapped DTO. */
    private final JsonReader.ReadObject<T> delegate;

    /** Per-field config snapshot consulted on every call. */
    private final Map<String, RuntimeRestrictedFieldConfig> perField;

    /** Resolves the current principal's role set on every call. */
    private final SecurityContextAccessor accessor;

    RestrictedFieldReadObject(
        final DslJson<?> dslJson, final JsonReader.ReadObject<T> delegate,
        final Map<String, RuntimeRestrictedFieldConfig> perField, final SecurityContextAccessor accessor) {

        this.dslJson = dslJson;
        this.delegate = delegate;
        this.perField = perField;
        this.accessor = accessor;
    }

    @Override
    @SuppressWarnings({
        "rawtypes", "unchecked"
    })
    public T read(final JsonReader reader) throws IOException {

        if (allWriteGatesAuthorised()) {

            return delegate.read(reader);
        }
        final Map<String, Object> map = ObjectConverter.deserializeMap(reader);
        rejectUnauthorisedKeys(map);
        final JsonWriter scratch = dslJson.newWriter();
        ObjectConverter.serializeMap(map, scratch);
        final JsonReader replay = dslJson.newReader(scratch.toByteArray());
        replay.getNextToken();
        return delegate.read(replay);
    }

    private boolean allWriteGatesAuthorised() {

        for (final RuntimeRestrictedFieldConfig config: perField.values()) {

            if (config.onWrite() && !hasAnyRole(config)) {

                return false;
            }
        }
        return true;
    }

    private boolean hasAnyRole(final RuntimeRestrictedFieldConfig config) {

        for (final String role: config.roles()) {

            if (accessor.hasRole(role)) {

                return true;
            }
        }
        return false;
    }

    private void rejectUnauthorisedKeys(final Map<String, Object> map) {

        for (final Map.Entry<String, RuntimeRestrictedFieldConfig> entry: perField.entrySet()) {

            final RuntimeRestrictedFieldConfig config = entry.getValue();
            final String fieldName = entry.getKey();

            if (config.onWrite() && !hasAnyRole(config) && map.containsKey(fieldName)) {

                throw new RestrictedFieldWriteException(fieldName);
            }
        }
    }
}
