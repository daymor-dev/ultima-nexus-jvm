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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Pure property-classification predicates used by
 * {@link PatchApplierGenerator} to decide which fields a generated
 * {@code PatchApplier} touches and how.
 *
 * <p>
 * These questions are answered from the property (and entity metadata)
 * alone — they hold no generator state — so they live apart from the
 * generator that composes their answers into emitted code.
 * </p>
 *
 * {@snippet :
 *
 * if (PatchPropertyClassifier.isApplicable(property)) {
 *
 *     // include the field in the generated merge-patch switch
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchApplierGenerator
 * @since  0.9.0
 */
final class PatchPropertyClassifier {

    private PatchPropertyClassifier() {

        // Not instantiable
    }

    /**
     * Returns the field names composing the entity's business key.
     *
     * @param  metadata the entity metadata
     * @return          the business-key field names, in declaration order
     */
    static Set<String> businessKeyFieldNames(final EntityMetadata metadata) {

        final Set<String> names = new LinkedHashSet<>();

        for (final BusinessKeyField.Component component: metadata.businessKey().components()) {

            names.add(component.fieldName());
        }
        return names;
    }

    /**
     * Returns whether any of the given properties makes the generated
     * apply-method emit an unchecked cast.
     *
     * @param  properties the properties
     * @return            {@code true} when an unchecked cast is emitted
     */
    static boolean hasParameterisedCollection(final List<PropertyDescriptor> properties) {

        return properties.stream().anyMatch(PatchPropertyClassifier::emitsUncheckedCast);
    }

    /**
     * Returns whether the property makes the generated apply-method emit
     * an unchecked cast — a parameterised {@code List} that is not a
     * wholesale-replaced set-element collection.
     *
     * @param  property the property
     * @return          {@code true} when the property emits an unchecked cast
     */
    static boolean emitsUncheckedCast(final PropertyDescriptor property) {

        if (property.isRelationship() || !(property.type() instanceof final ParameterizedTypeName parameterized)) {

            return false;
        }
        return !MergePatchWholesaleReplaceCases.isSetElementCollection(property)
            && parameterized.rawType.equals(SpringClassNames.LIST);
    }

    /**
     * Returns whether the property participates in merge-patch — every
     * property except a non-patchable collection relationship.
     *
     * @param  property the property
     * @return          {@code true} when the property is patchable
     */
    static boolean isApplicable(final PropertyDescriptor property) {

        return !isCollectionRelationship(property) || property.relationship().codegen().patchable();
    }

    /**
     * Returns whether the property is a to-many relationship.
     *
     * @param  property the property
     * @return          {@code true} when the property is a collection relationship
     */
    static boolean isCollectionRelationship(final PropertyDescriptor property) {

        return property.isRelationship() && property.relationship().isCollection();
    }
}
