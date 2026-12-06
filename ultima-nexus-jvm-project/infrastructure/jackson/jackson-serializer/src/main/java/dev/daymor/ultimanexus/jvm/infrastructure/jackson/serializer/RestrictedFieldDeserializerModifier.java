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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.DeserializationConfig;
import tools.jackson.databind.deser.BeanDeserializerBuilder;
import tools.jackson.databind.deser.SettableBeanProperty;
import tools.jackson.databind.deser.ValueDeserializerModifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Jackson {@link ValueDeserializerModifier} that decorates restricted
 * properties at deserializer-construction time with the
 * write-guard {@link RestrictedFieldSettableProperty}.
 *
 * <p>
 * For every bean deserializer Jackson builds, the modifier consults
 * the {@link RestrictedFieldRegistry} for the bean's type and
 * replaces every {@link SettableBeanProperty} that matches a
 * {@code @RestrictedField(onWrite = true)} component with a
 * delegating wrapper that throws
 * {@link dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException}
 * when an unauthorised principal supplies a value, and every
 * {@code onWrite = false} component masked on read with one that refuses the
 * mask itself as a value.
 * </p>
 *
 * <p>
 * Properties that carry no restriction (or that are neither
 * write-restricted nor masked on read) are left untouched, so the modifier is a
 * no-op for bean types without write-restricted fields.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
    justification = "Jackson modifier is a Spring-managed bean; never deserialised in practice. "
        + "ValueDeserializerModifier's Serializable contract is a vendor inheritance, not a real use case.")
public final class RestrictedFieldDeserializerModifier extends ValueDeserializerModifier {

    private static final long serialVersionUID = 1L;

    /** The registry of per-DTO field configurations. */
    private final transient RestrictedFieldRegistry registry;

    /** The security-context accessor. */
    private final transient SecurityContextAccessor accessor;

    /**
     * Builds the modifier.
     *
     * @param registry the registry of per-DTO field configurations.
     * @param accessor the security-context accessor.
     */
    public RestrictedFieldDeserializerModifier(
        final RestrictedFieldRegistry registry, final SecurityContextAccessor accessor) {

        super();
        this.registry = registry;
        this.accessor = accessor;
    }

    @Override
    public BeanDeserializerBuilder updateBuilder(
        final DeserializationConfig config, final BeanDescription.Supplier beanDesc,
        final BeanDeserializerBuilder builder) {

        final Map<String, RuntimeRestrictedFieldConfig> perField = registry.forDto(beanDesc.getBeanClass());

        if (perField.isEmpty()) {

            return builder;
        }
        final List<SettableBeanProperty> updates = new ArrayList<>();
        final Iterator<SettableBeanProperty> properties = builder.getProperties();

        while (properties.hasNext()) {

            final SettableBeanProperty property = properties.next();
            final RuntimeRestrictedFieldConfig field = perField.get(property.getName());

            if (field != null && RestrictedFieldValueDeserializer.guards(field)) {

                updates.add(new RestrictedFieldSettableProperty(property, field, accessor));
            }
        }

        for (final SettableBeanProperty replacement: updates) {

            builder.addOrReplaceProperty(replacement, true);
        }
        return builder;
    }
}
