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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.VersionedTarget;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseComponents;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.RelatedResponseTypes;
import dev.daymor.ultimanexus.jvm.processor.java.dto.NestedVersionedReference;
import dev.daymor.ultimanexus.jvm.processor.java.dto.NestedVersionedReference.Handling;

/**
 * Finds the to-one references to versioned entities that a generated mapper carries nested inside its own type.
 *
 * <p>
 * A related versioned row is a read-only reference inside its owner. Towards the owner's response it is published with
 * its version, read from the {@code VersionLedger} as the related entity's own mapper does. Towards the owner's entity
 * it is left without a version, and the owner never writes the row back.
 * </p>
 *
 * {@snippet :
 *
 * List<NestedVersionedReference> nested = NestedVersionedReferences.inEntity(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class NestedVersionedReferences {

    private NestedVersionedReferences() {

        // Not instantiable
    }

    /**
     * Returns the versioned entities the owner's entity mapper converts nested, at any depth.
     *
     * @param  metadata the owning entity.
     * @return          the conversions that leave a version out when the owner is written, and the callbacks that
     *                  record one when it is read.
     */
    static List<NestedVersionedReference> inEntity(final EntityMetadata metadata) {

        final List<NestedVersionedReference> nested = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && !MapperRelationshipPolicy.heldAsTypedId(metadata, property)) {

                addConversions(metadata, property, nested);
            }
        }
        return List.copyOf(nested);
    }

    private static void addConversions(
        final EntityMetadata metadata, final PropertyDescriptor property, final List<NestedVersionedReference> nested) {

        final boolean written = !MapperRelationshipPolicy.isIgnored(metadata, property, false);

        for (final VersionedTarget target: property.relationship().mapping().versionedReach()) {

            // The owner's own type is converted by the mapper's own methods and recorded by its own callback.
            if (target.entityType().equals(metadata.entityTypeName())) {

                continue;
            }

            if (written) {

                nested.add(new NestedVersionedReference(target.modelType(), target.entityType(), Handling.LEAVE_OUT));
            }

            if (!target.modelType().equals(target.entityType())) {

                nested.add(new NestedVersionedReference(target.entityType(), target.modelType(), Handling.RECORD));
            }
        }
    }

    /**
     * Returns the related versioned entities the owner's response publishes through their own response records.
     *
     * @param  metadata   the owning entity.
     * @param  properties the owner's components.
     * @param  related    the response records of the related entities.
     * @return            one reference per to-one component retyped to a versioned entity's response.
     */
    static List<NestedVersionedReference> inResponse(
        final EntityMetadata metadata, final List<PropertyDescriptor> properties, final RelatedResponseTypes related) {

        final List<NestedVersionedReference> nested = new ArrayList<>();

        for (final PropertyDescriptor property: RelatedResponseComponents.retypedOnly(properties, related)) {

            for (final VersionedTarget target: property.relationship().mapping().versionedReach()) {

                final ClassName response = related.responseFor(target.sourceType());

                if (response != null && !target.entityType().equals(metadata.entityTypeName())) {

                    nested.add(new NestedVersionedReference(target.modelType(), response, Handling.PUBLISH));
                }
            }
        }
        return List.copyOf(nested);
    }
}
