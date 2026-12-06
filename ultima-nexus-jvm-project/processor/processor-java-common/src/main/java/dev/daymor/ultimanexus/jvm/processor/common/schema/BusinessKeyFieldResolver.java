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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Pairs the business-key field names a backend detected with the resolved
 * properties carrying them.
 *
 * <p>
 * The detection reports names only, while every consumer — the lookup
 * endpoint, the repository query, and the generated test data — needs the
 * declared type alongside each name. Resolving that pairing in one place keeps
 * each input language reporting the same business key for the same
 * declaration.
 * </p>
 *
 * {@snippet :
 *
 * BusinessKeyField businessKey = BusinessKeyFieldResolver.resolve(businessKeyConfig, properties);
 *
 * if (!businessKey.components().isEmpty()) {
 *
 *     generateBusinessKeyLookup(businessKey);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BusinessKeyField
 * @since  0.9.0
 */
public final class BusinessKeyFieldResolver {

    private BusinessKeyFieldResolver() {

        // Not instantiable
    }

    /**
     * Resolves the detected business-key names against the entity's
     * properties.
     *
     * <p>
     * A name with no matching property means the key cannot be built at all,
     * so the whole key is reported absent rather than partially — a partial
     * key would generate a lookup that silently ignores one of its
     * components.
     * </p>
     *
     * @param  businessKey the declared business-key configuration
     * @param  properties  the entity's resolved properties
     * @return             the business key, or {@link BusinessKeyField#NONE}
     *                     when none was declared or one could not be resolved
     */
    public static
        BusinessKeyField resolve(final BusinessKeyConfig businessKey, final List<PropertyDescriptor> properties) {

        final List<String> fieldNames = businessKey.fieldNames();

        if (fieldNames.isEmpty()) {

            return BusinessKeyField.NONE;
        }
        final List<BusinessKeyField.Component> components = new ArrayList<>(fieldNames.size());

        for (final String fieldName: fieldNames) {

            for (final PropertyDescriptor property: properties) {

                if (property.fieldName().equals(fieldName)) {

                    components.add(new BusinessKeyField.Component(fieldName, property.type()));
                }
            }
        }

        if (components.size() != fieldNames.size()) {

            return BusinessKeyField.NONE;
        }
        return BusinessKeyField.of(components);
    }
}
