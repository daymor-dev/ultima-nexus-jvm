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
import java.util.function.BiFunction;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.JsonWriter;
import com.dslplatform.json.ObjectConverter;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;
import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosure;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * {@link JsonWriter.WriteObject} wrapper that masks restricted
 * fields on response payloads when the current principal lacks the
 * required role.
 *
 * <p>
 * Holds a reference to the runtime {@link JsonWriter.WriteObject}
 * DSL-JSON built for the wrapped DTO type. On each call the wrapper
 * checks the security context against the per-field configuration:
 * when every restricted-and-read-gated field is authorised, control
 * passes straight to the delegate (fast path). Otherwise the
 * wrapper emits the delegate's JSON into a scratch
 * {@link JsonWriter}, parses it back as a
 * {@code Map<String, Object>}, rewrites or removes the
 * unauthorised entries, and re-serialises the masked map.
 * </p>
 *
 * @param  <T> the DTO type
 * @author     Malcolm Rozé
 * @see        RestrictedFieldDslJsonCustomizer
 * @see        SecurityContextAccessor
 * @since      0.9.0
 */
final class RestrictedFieldWriteObject<T> implements JsonWriter.WriteObject<T> {

    /** Engine reused for the scratch writer + map reader. */
    private final DslJson<?> dslJson;

    /** Runtime writer DSL-JSON built for the wrapped DTO. */
    private final JsonWriter.WriteObject<T> delegate;

    /** Per-field config snapshot consulted on every call. */
    private final Map<String, RuntimeRestrictedFieldConfig> perField;

    /** Applies the per-field {@code MaskStrategy} to unauthorized reads. */
    private final BiFunction<String, MaskFunction, String> maskApplier;

    /** The shared read-restriction rule every output format honours. */
    private final FieldDisclosureDecisions disclosures;

    RestrictedFieldWriteObject(
        final DslJson<?> dslJson, final JsonWriter.WriteObject<T> delegate,
        final Map<String, RuntimeRestrictedFieldConfig> perField, final SecurityContextAccessor accessor,
        final BiFunction<String, MaskFunction, String> maskApplier) {

        this.dslJson = dslJson;
        this.delegate = delegate;
        this.perField = perField;
        this.maskApplier = maskApplier;
        this.disclosures = new FieldDisclosureDecisions(dtoType -> Map.of(), accessor);
    }

    @Override
    public void write(final JsonWriter writer, @Nullable final T value) {

        if (value == null || allReadGatesAuthorised()) {

            delegate.write(writer, value);
            return;
        }

        try {

            final JsonWriter scratch = dslJson.newWriter();
            delegate.write(scratch, value);
            final byte[] rendered = scratch.toByteArray();
            final Map<String, Object> map = readMap(rendered);
            applyMask(map);
            ObjectConverter.serializeMap(map, writer);
        } catch (final IOException e) {

            throw new SerializationException(
                "Failed to apply @RestrictedField mask through DSL-JSON for type " + value.getClass().getName(), e);
        }
    }

    private boolean allReadGatesAuthorised() {

        for (final RuntimeRestrictedFieldConfig config: perField.values()) {

            if (disclosures.decide(config) != FieldDisclosure.VISIBLE) {

                return false;
            }
        }
        return true;
    }

    private Map<String, Object> readMap(final byte[] bytes) throws IOException {

        final JsonReader<?> reader = dslJson.newReader(bytes);
        reader.getNextToken();
        return ObjectConverter.deserializeMap(reader);
    }

    private void applyMask(final Map<String, Object> map) {

        for (final Map.Entry<String, RuntimeRestrictedFieldConfig> entry: perField.entrySet()) {

            final RuntimeRestrictedFieldConfig config = entry.getValue();
            final FieldDisclosure disclosure = disclosures.decide(config);

            if (disclosure == FieldDisclosure.VISIBLE) {

                continue;
            }

            final String fieldName = entry.getKey();

            if (disclosure == FieldDisclosure.HIDDEN) {

                map.remove(fieldName);
                continue;
            }

            final Object current = map.get(fieldName);

            if (current == null) {

                continue;
            }
            map.put(fieldName, maskApplier.apply(current.toString(), config.mask()));
        }
    }
}
