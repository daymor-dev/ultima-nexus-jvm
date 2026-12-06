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

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.SettableBeanProperty;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientWire;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

/**
 * Jackson {@link SettableBeanProperty} delegating wrapper that
 * raises {@link RestrictedFieldWriteException} when an unauthorised
 * principal supplies a value for a write-restricted DTO component.
 *
 * <p>
 * Installed by the {@code RestrictedFieldDeserializerModifier} on
 * every {@code @RestrictedField(onWrite = true)} property. When the
 * inbound request body populates the property and the current
 * principal lacks any of the required roles, the wrapper throws
 * before the value is set on the in-flight bean — the
 * exception is mapped to HTTP 403 Forbidden by the framework's
 * web-exception handler.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedFieldSettableProperty extends SettableBeanProperty.Delegating {

    private static final long serialVersionUID = 1L;

    /** The per-field authorisation configuration. */
    private final RuntimeRestrictedFieldConfig config;

    /** The accessor used to look up the active principal. */
    private final SecurityContextAccessor accessor;

    /**
     * Wraps the delegate with the write-side authorisation guard.
     *
     * @param delegate the delegate property.
     * @param config   the resolved per-field configuration.
     * @param accessor the security-context accessor.
     */
    RestrictedFieldSettableProperty(
        final SettableBeanProperty delegate, final RuntimeRestrictedFieldConfig config,
        final SecurityContextAccessor accessor) {

        super(wrapValueDeserializer(delegate, config, accessor));
        this.config = config;
        this.accessor = accessor;
    }

    @Override
    protected SettableBeanProperty withDelegate(final SettableBeanProperty replacement) {

        return new RestrictedFieldSettableProperty(replacement, config, accessor);
    }

    private static SettableBeanProperty wrapValueDeserializer(
        final SettableBeanProperty delegate, final RuntimeRestrictedFieldConfig config,
        final SecurityContextAccessor accessor) {

        if (!delegate.hasValueDeserializer()) {

            return delegate;
        }
        final ValueDeserializer<Object> current = delegate.getValueDeserializer();

        if (current instanceof RestrictedFieldValueDeserializer) {

            return delegate;
        }
        return delegate
            .withValueDeserializer(new RestrictedFieldValueDeserializer(current, delegate.getName(), config, accessor));
    }

    @Override
    public void deserializeAndSet(final JsonParser parser, final DeserializationContext ctxt, final Object instance) {

        guard(ctxt);
        delegate.deserializeAndSet(parser, ctxt, instance);
    }

    @Override
    public Object deserializeSetAndReturn(
        final JsonParser parser, final DeserializationContext ctxt, final Object instance) {

        guard(ctxt);
        return delegate.deserializeSetAndReturn(parser, ctxt, instance);
    }

    @Override
    public void set(final DeserializationContext ctxt, final Object instance, final Object value) {

        guard(ctxt);
        delegate.set(ctxt, instance, value);
    }

    @Override
    public Object setAndReturn(final DeserializationContext ctxt, final Object instance, final Object value) {

        guard(ctxt);
        return delegate.setAndReturn(ctxt, instance, value);
    }

    private void guard(final DeserializationContext ctxt) {

        if (!config.onWrite() || Boolean.TRUE.equals(ctxt.getAttribute(ClientWire.ATTRIBUTE)) || isAuthorised()) {

            return;
        }
        throw new RestrictedFieldWriteException(getName());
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
