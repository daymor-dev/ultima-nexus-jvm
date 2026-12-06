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

package dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer;

import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.std.DelegatingDeserializer;
import tools.jackson.databind.jsontype.TypeDeserializer;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;
import dev.daymor.ultimanexus.jvm.application.contract.security.MaskedReadWrite;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

/**
 * Jackson {@link ValueDeserializer} delegating wrapper that raises
 * {@link RestrictedFieldWriteException} when an unauthorised
 * principal supplies a value for a write-restricted record component
 * or bean property, and {@link InvalidInputException} when a principal
 * who reads an {@code onWrite = false} field masked supplies the mask
 * itself as its value.
 *
 * <p>
 * The second refusal keeps a masked read-model from overwriting the stored
 * value when it is saved again; the mask is recognised by the shared
 * {@link MaskedReadWrite} rule against the mask the serializer would write for
 * the same principal.
 * </p>
 *
 * <p>
 * Required because Jackson's
 * {@code ValueDeserializerModifier#updateBuilder} hook only
 * intercepts bean-style deserialisers; record types bind through a
 * separate {@code PropertyBasedCreator} path that consults the
 * creator-property's value-deserialiser directly. Wrapping the
 * value-deserialiser therefore guards both shapes uniformly: the
 * field-level write check runs as soon as Jackson decodes a value
 * for a restricted property, before that value can reach the
 * canonical constructor or setter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedFieldValueDeserializer extends DelegatingDeserializer {

    private static final long serialVersionUID = 1L;

    /** The restricted-property name (for error messages). */
    private final String propertyName;

    /** The per-field authorisation configuration. */
    private final transient RuntimeRestrictedFieldConfig config;

    /** The accessor used to look up the active principal. */
    private final transient SecurityContextAccessor accessor;

    /** The rule refusing the mask as a value, absent when the field is not masked on read. */
    private final transient @Nullable MaskedReadWrite maskedRead;

    /**
     * Wraps the delegate value-deserialiser with the write-side
     * authorisation guard.
     *
     * @param delegate     the delegate value-deserialiser.
     * @param propertyName the restricted-property name (used in
     *                     error messages).
     * @param config       the resolved per-field configuration.
     * @param accessor     the security-context accessor.
     */
    RestrictedFieldValueDeserializer(
        final ValueDeserializer<?> delegate, final String propertyName, final RuntimeRestrictedFieldConfig config,
        final SecurityContextAccessor accessor) {

        super(delegate);
        this.propertyName = propertyName;
        this.config = config;
        this.accessor = accessor;
        this.maskedRead = maskedReadOf(propertyName, config);
    }

    /**
     * Returns whether the field needs this wrapper: it is write-restricted, or
     * a principal without its roles reads it masked.
     *
     * @param  config the field's configuration.
     * @return        {@code true} when a write to the field is guarded.
     */
    static boolean guards(final RuntimeRestrictedFieldConfig config) {

        return config.onWrite() || masksOnRead(config);
    }

    private static boolean masksOnRead(final RuntimeRestrictedFieldConfig config) {

        return !config.onWrite()
            && config.onRead()
            && config.mask() != MaskStrategy.EXCLUDE
            && !config.roles().isEmpty();
    }

    private static @Nullable
        MaskedReadWrite maskedReadOf(final String propertyName, final RuntimeRestrictedFieldConfig config) {

        if (!masksOnRead(config)) {

            return null;
        }
        return new MaskedReadWrite(propertyName, config.roles(), config.mask());
    }

    @Override
    protected ValueDeserializer<?> newDelegatingInstance(final ValueDeserializer<?> newDelegatee) {

        return new RestrictedFieldValueDeserializer(newDelegatee, propertyName, config, accessor);
    }

    @Override
    public Object deserialize(final JsonParser parser, final DeserializationContext ctxt) {

        guard(ctxt);
        return refuseMask(ctxt, super.deserialize(parser, ctxt));
    }

    @Override
    public Object deserialize(final JsonParser parser, final DeserializationContext ctxt, final Object intoValue) {

        guard(ctxt);
        return refuseMask(ctxt, super.deserialize(parser, ctxt, intoValue));
    }

    @Override
    public Object deserializeWithType(
        final JsonParser parser, final DeserializationContext ctxt, final TypeDeserializer typeDeserializer) {

        guard(ctxt);
        return refuseMask(ctxt, super.deserializeWithType(parser, ctxt, typeDeserializer));
    }

    private void guard(final DeserializationContext ctxt) {

        if (!config.onWrite() || Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE)) || isAuthorised()) {

            return;
        }
        throw new RestrictedFieldWriteException(propertyName);
    }

    private @Nullable Object refuseMask(final DeserializationContext ctxt, final @Nullable Object value) {

        if (maskedRead == null || Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE))) {

            return value;
        }

        if (maskedRead.echoedBy(value, this::holdsAny)) {

            throw new InvalidInputException(
                "Field '" + propertyName + "' holds the masked value the current principal reads, not a real one");
        }
        return value;
    }

    private boolean holdsAny(final Set<String> roles) {

        return roles.stream().anyMatch(accessor::hasRole);
    }

    private boolean isAuthorised() {

        final Optional<Principal> principal = accessor.currentPrincipal();

        if (principal.isEmpty()) {

            return false;
        }

        for (final String role: config.roles()) {

            if (accessor.hasRole(role)) {

                return true;
            }
        }
        return false;
    }
}
