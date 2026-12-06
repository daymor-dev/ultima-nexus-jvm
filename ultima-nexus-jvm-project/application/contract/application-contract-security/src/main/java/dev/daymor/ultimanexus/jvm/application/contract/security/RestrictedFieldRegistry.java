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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral registry of {@code @RestrictedField} metadata,
 * keyed by DTO class and field name.
 *
 * <p>
 * Populated at startup by the framework's generated
 * {@link RestrictedFieldRegistryContribution} beans (one per
 * {@code @Secured(fieldAccess = true)} entity); consumed by every
 * serializer adapter (Jackson, DSL-JSON, ...) that needs to know
 * which properties of a DTO carry an authorisation gate.
 * </p>
 *
 * <p>
 * The serializer adapter looks up the DTO class once when the
 * serializer for that type is built, then consults the per-field
 * {@link RuntimeRestrictedFieldConfig} on every serialisation /
 * deserialisation call.
 * </p>
 *
 * {@snippet :
 *
 * RestrictedFieldRegistry registry = injectedBean;
 * Map<String, RuntimeRestrictedFieldConfig> perField = registry.forDto(EmployeeResponse.class);
 *
 * if (!perField.isEmpty()) {
 *
 *     // wrap each restricted property writer with the masking decorator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RuntimeRestrictedFieldConfig
 * @see    RestrictedFieldRegistryContribution
 * @since  0.9.0
 */
public interface RestrictedFieldRegistry {

    /**
     * Returns the per-field configuration for the given DTO class.
     *
     * @param  dtoType the DTO class (response or request record /
     *                 class)
     * @return         the per-field configuration map, or an empty
     *                 map when the DTO has no {@code @RestrictedField}
     *                 components
     */
    Map<String, RuntimeRestrictedFieldConfig> forDto(Class<?> dtoType);

    /**
     * Returns the configuration for a single field, or {@code null}
     * when the field carries no restriction.
     *
     * @param  dtoType   the DTO class
     * @param  fieldName the property / record component name
     * @return           the per-field configuration, or {@code null}
     *                   when the field is unrestricted
     */
    @Nullable
    default RuntimeRestrictedFieldConfig forField(final Class<?> dtoType, final String fieldName) {

        return forDto(dtoType).get(fieldName);
    }
}
