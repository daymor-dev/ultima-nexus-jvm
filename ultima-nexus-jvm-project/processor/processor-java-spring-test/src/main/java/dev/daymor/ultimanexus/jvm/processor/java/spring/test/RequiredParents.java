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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * The references a generated test must store a parent row for before it can
 * store one of the entity's own.
 *
 * <p>
 * A required to-one reference is a {@code NOT NULL} foreign key: a row without
 * it is refused by the store, and a row pointing at nothing is refused too. So
 * the generated tests of such an entity store a parent first, through the
 * parent's own generated test-data builder, and hang the entity's row on it —
 * for every such reference, and recursively, because the parent's builder does
 * the same for its own required parents.
 * </p>
 *
 * <p>
 * Only an entity kept by JPA is covered: its tests store rows through an
 * {@code EntityManager}, and the other stores seed through their own paths.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> parents = RequiredParents.of(metadata); // [pallet] for a Carton on a Pallet
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RequiredParents {

    /** The suffix of a generated test-data builder. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    private RequiredParents() {

        // Not instantiable
    }

    /**
     * Returns the entity's required references a test must store a parent for.
     *
     * @param  metadata the entity metadata.
     * @return          the owning, non-nullable to-one references, in declaration order; empty when the entity
     *                  is not kept by JPA.
     */
    public static List<PropertyDescriptor> of(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasJpaOutput()) {

            return List.of();
        }
        final String ownedThrough = metadata.ownership().through();

        return metadata.properties().stream().filter(property -> isRequiredParent(property, ownedThrough)).toList();
    }

    /**
     * Returns whether a test must store a parent before storing the entity.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity has a required reference.
     */
    public static boolean apply(final EntityMetadata metadata) {

        return !of(metadata).isEmpty();
    }

    /**
     * Returns the generated test-data builder of a reference's target.
     *
     * @param  parent the required reference.
     * @return        the target's builder type.
     */
    public static ClassName builderOf(final PropertyDescriptor parent) {

        final RelationshipDescriptor relationship = parent.relationship();
        return ClassName.get(relationship.targetEntityType().packageName(),
            relationship.targetSourceType().simpleName() + BUILDER_SUFFIX);
    }

    // An entity owned through a parent has no row anybody may reach until it names a parent, so its parent is
    // required whatever the declaration says about nullability.
    private static boolean isRequiredParent(final PropertyDescriptor property, final String ownedThrough) {

        return property.fieldName().equals(ownedThrough) || isRequiredParent(property);
    }

    private static boolean isRequiredParent(final PropertyDescriptor property) {

        return property.isRelationship()
            && property.relationship().isToOne()
            && property.relationship().mappedBy().isEmpty()
            && !property.isNullable();
    }
}
