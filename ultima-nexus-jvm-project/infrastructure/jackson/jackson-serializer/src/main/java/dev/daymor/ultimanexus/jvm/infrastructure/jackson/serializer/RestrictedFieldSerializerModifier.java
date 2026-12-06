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
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Jackson {@link ValueSerializerModifier} that decorates restricted
 * properties at serializer-construction time with a
 * principal-conditional {@link RestrictedFieldPropertyWriter}.
 *
 * <p>
 * On every bean serializer Jackson builds, the modifier consults
 * the {@link RestrictedFieldRegistry} for the bean's type. When the
 * type advertises any {@code @RestrictedField}-annotated component,
 * each matching {@link BeanPropertyWriter} is replaced with a
 * {@link RestrictedFieldPropertyWriter} that consults the
 * {@link SecurityContextAccessor} at write time and applies the
 * field's masking strategy when the principal lacks the required
 * roles.
 * </p>
 *
 * <p>
 * Properties that carry no restriction (or whose restriction has
 * {@code onRead = false}) are left untouched, so the modifier is a
 * no-op for every bean type without restricted fields.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
    justification = "Jackson modifier is a Spring-managed bean; never deserialised in practice. "
        + "ValueSerializerModifier's Serializable contract is a vendor inheritance, not a real use case.")
public final class RestrictedFieldSerializerModifier extends ValueSerializerModifier {

    private static final long serialVersionUID = 1L;

    /** The registry of per-DTO field configurations. */
    private final transient RestrictedFieldRegistry registry;

    /** The security-context accessor. */
    private final transient SecurityContextAccessor accessor;

    /** The masking function — typically {@code MaskApplier::apply}. */
    private final transient BiFunction<String, MaskFunction, String> maskApplier;

    /** The shared read-restriction rule every output format honours. */
    private final transient FieldDisclosureDecisions disclosures;

    /**
     * Builds the modifier.
     *
     * @param registry    the registry of per-DTO field
     *                    configurations.
     * @param accessor    the security-context accessor.
     * @param maskApplier the masking function (typically
     *                    {@code MaskApplier::apply}).
     */
    public RestrictedFieldSerializerModifier(
        final RestrictedFieldRegistry registry, final SecurityContextAccessor accessor,
        final BiFunction<String, MaskFunction, String> maskApplier) {

        super();
        this.registry = registry;
        this.accessor = accessor;
        this.maskApplier = maskApplier;
        this.disclosures = new FieldDisclosureDecisions(registry, accessor);
    }

    @Override
    public List<BeanPropertyWriter> changeProperties(
        final SerializationConfig config, final BeanDescription.Supplier beanDesc,
        final List<BeanPropertyWriter> beanProperties) {

        final Map<String, RuntimeRestrictedFieldConfig> perField = registry.forDto(beanDesc.getBeanClass());

        if (perField.isEmpty()) {

            return beanProperties;
        }
        final List<BeanPropertyWriter> result = new ArrayList<>(beanProperties.size());

        for (final BeanPropertyWriter writer: beanProperties) {

            final RuntimeRestrictedFieldConfig field = perField.get(writer.getName());

            if (field != null && field.onRead()) {

                result.add(new RestrictedFieldPropertyWriter(writer, field, disclosures, maskApplier));
            } else {

                result.add(writer);
            }
        }
        return result;
    }
}
