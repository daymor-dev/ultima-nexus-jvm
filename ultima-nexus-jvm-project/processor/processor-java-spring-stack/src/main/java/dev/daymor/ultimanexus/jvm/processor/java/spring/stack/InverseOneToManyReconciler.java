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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Emits the owning-side foreign-key reconciliation a wholesale-replace
 * PATCH needs when the patched collection is the <em>inverse</em> side
 * of a bidirectional {@code @OneToMany(mappedBy = ...)}.
 *
 * <p>
 * For a {@code @ManyToMany} (or an owning-side relationship) the parent
 * owns the association, so rebuilding the parent with the new child set
 * is enough — Hibernate persists the join rows. For an inverse
 * {@code @OneToMany} the child owns the foreign key, and JPA ignores
 * inverse-side collection state, so the rebuilt parent never updates the
 * children's foreign key. This emitter re-points each resolved child's
 * {@code @ManyToOne} back-reference to the parent and nulls the
 * foreign key on any previously-linked child dropped from the set,
 * issuing the mutations through the applier's {@code EntityManager}
 * within the patch transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InverseOneToManyReconciler {

    /** The applier's {@code @PersistenceContext EntityManager} field name. */
    private static final String ENTITY_MANAGER = "entityManager";

    private InverseOneToManyReconciler() {

        // Not instantiable
    }

    /**
     * Returns whether the property is the inverse side of a
     * bidirectional {@code @OneToMany(mappedBy = ...)} — the only shape
     * whose wholesale-replace needs owning-side reconciliation.
     *
     * @param  property the collection-relationship property
     * @return          {@code true} when the property is an inverse
     *                  {@code @OneToMany}
     */
    static boolean isInverseOneToMany(final PropertyDescriptor property) {

        final RelationshipDescriptor relationship = property.relationship();

        if (relationship == null) {

            return false;
        }
        return relationship.type() == RelationshipDescriptor.Type.ONE_TO_MANY
            && relationship.bidirectional()
            && !relationship.mappedBy().isEmpty();
    }

    /**
     * Returns whether the applier reconciles the owning side itself: the inverse side of a bidirectional
     * {@code @OneToMany}, on the JPA store, whose applier holds the entity manager the reconciliation runs through.
     * The other stores' adapters re-parent the children by foreign key when they write the owner, from the ids the
     * patched collection carries.
     *
     * @param  plan     the entity's adapter plan.
     * @param  property the collection-relationship property
     * @return          {@code true} when the applier emits the reconciliation
     */
    static boolean reconciles(final AdapterPlan plan, final PropertyDescriptor property) {

        return plan.hasJpaOutput() && isInverseOneToMany(property);
    }

    /**
     * Appends the owning-side reconciliation statements after the
     * builder field has been set to {@code resolved}. The reconciliation
     * re-points each resolved child to {@code targetParam} and nulls the
     * foreign key on every previously-linked child no longer present.
     *
     * @param method        the surrounding applier method builder
     * @param property      the inverse {@code @OneToMany} property
     * @param targetParam   the existing-parent parameter name
     * @param resolvedLocal the local holding the resolved child set
     */
    static void appendReconciliation(
        final MethodSpec.Builder method, final PropertyDescriptor property, final String targetParam,
        final String resolvedLocal) {

        final RelationshipDescriptor relationship = property.relationship();
        final ClassName childType = relationship.targetEntityType();
        final String backReference = relationship.mappedBy();
        final String collectionGetter = "get" + NamingConventions.capitalize(property.fieldName());

        method.beginControlFlow("for (final $T child : $N)", childType, resolvedLocal)
            .addStatement("$N.merge(child.toBuilder().$N($N).build())", ENTITY_MANAGER, backReference, targetParam)
            .endControlFlow();
        method.beginControlFlow("for (final $T existing : $N.$N())", childType, targetParam, collectionGetter)
            .beginControlFlow("if (!$N.contains(existing))", resolvedLocal)
            .addStatement("$N.merge(existing.toBuilder().$N(null).build())", ENTITY_MANAGER, backReference)
            .endControlFlow()
            .endControlFlow();
    }
}
