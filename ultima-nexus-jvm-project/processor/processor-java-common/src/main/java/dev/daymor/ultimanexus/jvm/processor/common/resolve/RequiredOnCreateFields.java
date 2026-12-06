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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ParameterizedTypeName;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.AnnotationSpecs;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Marks the fields a create must carry with
 * {@code @NotNull(groups = RequiredOnCreate.class)}.
 *
 * <p>
 * A field is required on create when the client supplies it and the row
 * cannot be stored without it: a non-null, non-primitive scalar, enum or
 * temporal that the create request carries and no server-side step fills in.
 * The identifier, the version and audit columns, the owner, a state machine's
 * state, formula and other read-only fields are excluded — the server sets
 * them. A field only privileged callers may write stays required when the row
 * needs it: a create leaving it out is refused naming it, and a caller without
 * the field's role therefore cannot create such a row at all. A field that
 * already declares a presence constraint ({@code @NotNull}, {@code @NotBlank},
 * {@code @NotEmpty}) keeps it as declared.
 * </p>
 *
 * <p>
 * The constraint sits in its own group, so it is checked only by create
 * endpoints: a replacement is not held to it. Only a REST create validates the
 * group, so an entity without a REST input is left unmarked.
 * Relationships, embedded values and collections are not marked — whether
 * one is required is a property of the aggregate the field points into, not
 * of its presence in the body — and a missing one is refused by the
 * database's own {@code NOT NULL} constraint instead, which the error
 * handling answers with a client error.
 * </p>
 *
 * {@snippet :
 *
 * List<PropertyDescriptor> marked
 *     = RequiredOnCreateFields.marked(properties, source, dtoConfig, persistenceFlags.ownership(), adapterPlan);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RequiredOnCreateFields {

    /** Name of the identifier field, which the server always assigns. */
    private static final String ID_FIELD = "id";

    /** The {@code @NotNull(groups = RequiredOnCreate.class)} constraint a required field gains. */
    private static final AnnotationSpec REQUIRED_ON_CREATE = AnnotationSpec.builder(ProcessorClassNames.NOT_NULL)
        .addMember("groups", "$T.class", ProcessorClassNames.REQUIRED_ON_CREATE)
        .build();

    private RequiredOnCreateFields() {

        // Not instantiable
    }

    /**
     * Returns the properties with every field a create must carry marked
     * {@code @NotNull(groups = RequiredOnCreate.class)}.
     *
     * @param  properties the entity's properties, in declaration order.
     * @param  source     the annotated source type, read for its
     *                    {@code @DtoField} and {@code @StateMachine}
     *                    declarations.
     * @param  dtoConfig  the resolved DTO configuration, deciding which
     *                    fields the create request carries.
     * @param  ownership  the entity's row ownership, whose owner the server
     *                    assigns.
     * @param  plan       the entity's adapters; every write transport — REST,
     *                    messaging, the command line, gRPC — validates a create
     *                    against the create group, so only an entity with no
     *                    input at all is left unmarked.
     * @return            the properties, in the same order, with the create
     *                    constraint added where it applies.
     */
    public static List<PropertyDescriptor> marked(
        final List<PropertyDescriptor> properties, final SourceType source, final DtoConfig dtoConfig,
        final OwnershipConfig ownership, final AdapterPlan plan) {

        if (!plan.hasAnyInput()) {

            return properties;
        }
        final Set<String> requestFields = DtoMembershipResolver.membersIn(properties, ID_FIELD, Set.of(),
            DtoFieldOverrideResolver.resolve(source), dtoConfig, DtoTarget.REQUEST);
        final List<PropertyDescriptor> marked = new ArrayList<>(properties.size());

        for (final PropertyDescriptor property: properties) {

            final boolean required
                = isClientSupplied(property.fieldName(), requestFields, ownership) && isRequirable(property);

            if (required) {

                marked.add(withCreateConstraint(property));
            } else {

                marked.add(property);
            }
        }
        return marked;
    }

    private static
        boolean isClientSupplied(final String field, final Set<String> requestFields, final OwnershipConfig ownership) {

        return requestFields.contains(field) && !ID_FIELD.equals(field) && !field.equals(ownership.ownerProperty());
    }

    private static boolean isRequirable(final PropertyDescriptor property) {

        return !property.isNullable()
            && !property.type().isPrimitive()
            && !property.isRelationship()
            && !property.isEmbeddable()
            && !property.isAutoEmbeddable()
            && !(property.type() instanceof ParameterizedTypeName)
            && !(property.type() instanceof ArrayTypeName)
            && !declaresPresence(property.annotations());
    }

    private static boolean declaresPresence(final List<AnnotationSpec> annotations) {

        return AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NOT_NULL)
            || AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NOT_BLANK)
            || AnnotationSpecs.containsAnnotation(annotations, ProcessorClassNames.NOT_EMPTY);
    }

    /**
     * Returns whether {@link #marked} marked the property as one a create
     * must carry.
     *
     * {@snippet :
     *
     * boolean required = RequiredOnCreateFields.isMarked(property);
     * }
     *
     * @param  property the property, as the metadata carries it.
     * @return          {@code true} when a create without it is refused.
     */
    public static boolean isMarked(final PropertyDescriptor property) {

        return property.annotations().contains(REQUIRED_ON_CREATE);
    }

    private static PropertyDescriptor withCreateConstraint(final PropertyDescriptor property) {

        final List<AnnotationSpec> annotations = new ArrayList<>(property.annotations().size() + 1);
        annotations.addAll(property.annotations());
        annotations.add(REQUIRED_ON_CREATE);
        return new PropertyDescriptor(property.fieldName(), property.type(), annotations, property.isEnum(),
            property.isEmbeddable(), property.isAutoEmbeddable(), property.relationship());
    }
}
