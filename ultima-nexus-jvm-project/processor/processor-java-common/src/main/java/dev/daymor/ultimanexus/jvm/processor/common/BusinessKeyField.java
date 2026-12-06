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

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * The business key (natural id) resolved for an entity, used to gate and
 * parameterise the generated {@code findBy<BusinessKey>} lookup surface.
 *
 * <p>
 * Carries the ordered business-key components (each a field name and its
 * JavaPoet type). The static {@link #NONE} sentinel represents an entity
 * with no business key; generators gate on {@link #isPresent()}. A single
 * component drives the {@code bySimpleNaturalId} fast path with the field's
 * own type as the path-variable type; two or more components drive the
 * compound {@code byNaturalId().using(...)} path, where the path carries a
 * single delimiter-joined {@link String} segment that the generated
 * repository fragment splits and coerces.
 * </p>
 *
 * {@snippet :
 *
 * BusinessKeyField bk
 *     = BusinessKeyField.of(List.of(new BusinessKeyField.Component("reference", ClassName.get(String.class))));
 *
 * boolean present = bk.isPresent();   // true
 *
 * boolean compound = bk.isCompound();  // false
 * }
 *
 * @param  components the ordered business-key components (declaration
 *                    order); empty when absent.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record BusinessKeyField(List<Component> components) {

    /** Sentinel for an entity with no business key. */
    public static final BusinessKeyField NONE = new BusinessKeyField(List.of());

    /**
     * Creates a business-key field with a defensive copy of
     * {@code components}.
     *
     * @param components the ordered business-key components.
     */
    public BusinessKeyField {

        components = List.copyOf(components);
    }

    /**
     * Factory creating a business key from its ordered components.
     *
     * @param  components the ordered business-key components.
     * @return            a new business-key field.
     */
    public static BusinessKeyField of(final List<Component> components) {

        return new BusinessKeyField(components);
    }

    /**
     * Returns whether a business key is present.
     *
     * @return {@code true} when at least one component is set.
     */
    public boolean isPresent() {

        return !components.isEmpty();
    }

    /**
     * Returns whether the business key spans two or more components.
     *
     * @return {@code true} for a compound natural id.
     */
    public boolean isCompound() {

        return components.size() > 1;
    }

    /**
     * Returns the lookup-key type threaded through the generic
     * adapter/port/service stack: the single component's own type for a
     * simple key, or {@code Map<String, Object>} (the ordered
     * attribute-name to value map) for a compound key.
     *
     * @return the lookup-key type.
     */
    public TypeName keyType() {

        if (isCompound()) {

            return ParameterizedTypeName.get(ClassName.get(Map.class), ClassName.get(String.class),
                ClassName.get(Object.class));
        }
        return components.get(0).type();
    }

    /**
     * A single business-key component: the record-component field name and
     * its JavaPoet type.
     *
     * @param  fieldName the business-key field name.
     * @param  type      the business-key field type.
     * @author           Malcolm Rozé
     * @since            0.9.0
     */
    public record Component(String fieldName, TypeName type) {}
}
