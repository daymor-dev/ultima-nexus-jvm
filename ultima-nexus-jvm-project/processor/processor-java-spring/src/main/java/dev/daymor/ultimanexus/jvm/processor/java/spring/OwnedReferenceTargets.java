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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * The to-one references of an entity that point at an owned entity, and the
 * ownership beans a generated adapter needs to ask whether the caller reads the
 * row each one names.
 *
 * <p>
 * A write stores a reference by identifier alone, so the adapter checks that the
 * row it names is one the caller may read before storing it; the referenced
 * entity's own ownership bean decides, so a reference can never reach further than
 * that entity's own endpoints do. Every method here answers for an entity with no
 * such reference by doing nothing, so an emitter can call them unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * OwnedReferenceTargets targets = OwnedReferenceTargets.of(metadata);
 *
 * targets.inject(adapter, constructor, "this.$N = $N");
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityMetadata#ownedTargetReferences()
 * @since  0.9.0
 */
public final class OwnedReferenceTargets {

    /**
     * The generated ownership bean's suffix, spelled out because the stack module that emits the bean depends on this
     * one.
     */
    private static final String SPEC_SUFFIX = "OwnershipSpec";

    /** The suffix of the field holding a referenced entity's ownership bean. */
    private static final String FIELD_SUFFIX = "Ownership";

    /** The references, in declaration order. */
    private final List<PropertyDescriptor> targets;

    private OwnedReferenceTargets(final List<PropertyDescriptor> ownedReferences) {

        this.targets = List.copyOf(ownedReferences);
    }

    /**
     * Resolves the references of an entity.
     *
     * @param  metadata the entity.
     * @return          its references to owned entities, possibly none.
     */
    public static OwnedReferenceTargets of(final EntityMetadata metadata) {

        return new OwnedReferenceTargets(metadata.ownedTargetReferences());
    }

    /**
     * Returns a resolution that holds no reference.
     *
     * @return the empty resolution.
     */
    public static OwnedReferenceTargets none() {

        return new OwnedReferenceTargets(List.of());
    }

    /**
     * Returns whether the entity references an owned entity.
     *
     * @return whether any write needs the check.
     */
    public boolean applies() {

        return !targets.isEmpty();
    }

    /**
     * Returns the references to check.
     *
     * @return the references, in declaration order.
     */
    public List<PropertyDescriptor> references() {

        return targets;
    }

    /**
     * Returns the name of the field holding the ownership bean of the entity a
     * reference points at.
     *
     * @param  reference one of {@link #references()}.
     * @return           the field name.
     */
    public static String fieldOf(final PropertyDescriptor reference) {

        return NamingConventions.decapitalize(entityNameOf(reference)) + FIELD_SUFFIX;
    }

    /**
     * Returns the simple name of the entity a reference points at, which keys its
     * ownership policy and names a refusal.
     *
     * @param  reference one of {@link #references()}.
     * @return           the referenced entity's simple name.
     */
    public static String entityNameOf(final PropertyDescriptor reference) {

        return reference.relationship().targetAccess().entityName();
    }

    /**
     * Returns the simple name of the source type a reference points at, which names a refusal.
     *
     * @param  reference one of {@link #references()}, or any to-one reference.
     * @return           the referenced source type's simple name.
     */
    public static String sourceNameOf(final PropertyDescriptor reference) {

        return reference.relationship().targetSourceType().simpleName();
    }

    /**
     * Declares one ownership-bean field and constructor parameter per distinct
     * referenced entity.
     *
     * @param adapter     the adapter type being built.
     * @param constructor its constructor, which receives the beans.
     * @param assignment  the constructor's field-assignment template.
     */
    public void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor, final String assignment) {

        final List<String> declared = new ArrayList<>();

        for (final PropertyDescriptor reference: targets) {

            final String field = fieldOf(reference);

            if (declared.contains(field)) {

                continue;
            }
            declared.add(field);
            final ClassName type = specType(reference);

            adapter.addField(FieldSpec.builder(type, field, Modifier.PRIVATE, Modifier.FINAL).build());
            constructor.addParameter(ParameterSpec.builder(type, field).addModifiers(Modifier.FINAL).build())
                .addStatement(assignment, field, field);
        }
    }

    private static ClassName specType(final PropertyDescriptor reference) {

        return ClassName.get(reference.relationship().targetEntityType().packageName(),
            entityNameOf(reference) + SPEC_SUFFIX);
    }
}
