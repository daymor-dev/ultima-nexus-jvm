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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bundles the property descriptors for an entity: the
 * generated entity's own declared properties, the resolved
 * embeddable types referenced by those properties, and the
 * constants each enum-typed property may hold.
 *
 * <p>
 * The constants are recorded where the front end can read the enum
 * declaration, so a consumer working from the metadata alone — a
 * generated request body, for instance — can name a valid value
 * without resolving the type again.
 * </p>
 *
 * {@snippet :
 *
 * PropertyCatalog catalog = new PropertyCatalog(properties, embeddableTypes, Map.of("status", List.of("ACTIVE")));
 *
 * List<String> constants = catalog.enumConstantsOf("status");
 * }
 *
 * @param  properties      the extracted property descriptors
 *                         (defensive copy)
 * @param  embeddableTypes the resolved embeddable types
 *                         (defensive copy)
 * @param  enumConstants   the declared constants of each enum-typed
 *                         property, keyed by field name, in declaration
 *                         order
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record PropertyCatalog(
    List<PropertyDescriptor> properties, List<EmbeddableTypeInfo> embeddableTypes,
    Map<String, List<String>> enumConstants) {

    /**
     * Creates a property catalog with defensive, order-preserving copies.
     *
     * @param properties      the property descriptors
     * @param embeddableTypes the embeddable types
     * @param enumConstants   the declared constants per enum-typed property
     */
    public PropertyCatalog {

        properties = List.copyOf(properties);
        embeddableTypes = List.copyOf(embeddableTypes);
        final Map<String, List<String>> constants = new LinkedHashMap<>(enumConstants.size());
        enumConstants.forEach((field, values) -> constants.put(field, List.copyOf(values)));
        enumConstants = Collections.unmodifiableMap(constants);
    }

    /**
     * Creates a property catalog that records no enum constants.
     *
     * @param properties      the property descriptors
     * @param embeddableTypes the embeddable types
     */
    public PropertyCatalog(final List<PropertyDescriptor> properties, final List<EmbeddableTypeInfo> embeddableTypes) {

        this(properties, embeddableTypes, Map.of());
    }

    /**
     * Returns the declared constants of an enum-typed property.
     *
     * @param  fieldName the property's field name
     * @return           its constants in declaration order, empty when none
     *                   are recorded
     */
    public List<String> enumConstantsOf(final String fieldName) {

        return enumConstants.getOrDefault(fieldName, List.of());
    }
}
