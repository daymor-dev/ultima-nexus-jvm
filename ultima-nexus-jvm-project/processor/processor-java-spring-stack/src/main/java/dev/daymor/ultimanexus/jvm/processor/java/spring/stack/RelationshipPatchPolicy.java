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

import java.util.Objects;
import java.util.stream.Stream;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.DomainReferences;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Decides how each relationship of an entity is patched: swapped by id, or refused.
 *
 * <p>
 * The patch walkers emit their cases from these answers, and the applier generator decides from the same
 * answers whether to emit the reference-loading helper the swap cases call — so the helper exists exactly
 * when a case calls it, rather than being derived separately and drifting.
 * </p>
 *
 * {@snippet :
 * RelationshipPatchPolicy relationships = new RelationshipPatchPolicy(metadata);
 *
 * if (relationships.loadsReferences(domainType)) {
 *
 *     builder.addMethod(loadReferenceHelper());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RelationshipPatchPolicy {

    /** The entity whose relationships are decided. */
    private final EntityMetadata metadata;

    /**
     * Creates the policy for one entity.
     *
     * @param metadata the entity whose relationships are decided.
     */
    RelationshipPatchPolicy(final EntityMetadata metadata) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
    }

    /**
     * Whether any relationship is swapped by id, and so calls the applier's reference-loading helper.
     *
     * <p>
     * A patchable collection is replaced wholesale from ids; a to-one is swapped only when its reference
     * can be rebuilt on the patched type — otherwise its case refuses the write.
     * </p>
     *
     * @param  patchedType the type whose builder the walkers populate.
     * @return             whether the helper is called.
     */
    boolean loadsReferences(final ClassName patchedType) {

        return Stream.concat(metadata.parentProperties().stream(), metadata.properties().stream())
            .filter(PropertyDescriptor::isRelationship)
            .anyMatch(property -> swapsById(property, patchedType));
    }

    /**
     * Returns whether the reference assigned for this relationship can be
     * rebuilt from an id.
     *
     * <p>
     * A swap rebuilds the reference through its builder. A generated entity
     * and a generated model both have one; the author's own source record
     * need not, and the framework's mappers already decline to construct it —
     * they map the relationship {@code ignore = true}. Declining here keeps
     * the applier consistent with them rather than emitting a call that may
     * not compile.
     * </p>
     *
     * @param  property    the relationship property being assigned.
     * @param  patchedType the type whose builder is being populated.
     * @return             whether the reference can be rebuilt from an id.
     */
    boolean rebuildsReference(final PropertyDescriptor property, final ClassName patchedType) {

        return patchedType.equals(metadata.entityTypeName())
            || !DomainReferences.modelFieldType(property).equals(property.relationship().targetSourceType());
    }

    private boolean swapsById(final PropertyDescriptor property, final ClassName patchedType) {

        if (property.relationship().isCollection()) {

            return property.relationship().codegen().patchable();
        }
        return rebuildsReference(property, patchedType);
    }
}
