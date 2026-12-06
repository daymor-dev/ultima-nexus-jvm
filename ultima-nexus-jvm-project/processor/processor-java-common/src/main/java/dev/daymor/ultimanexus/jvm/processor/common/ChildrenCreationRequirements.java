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

import java.util.Optional;
import java.util.stream.Stream;

import com.squareup.javapoet.TypeName;

/**
 * What a child's stack needs to serve the creation of its parent together with
 * its children, answered once for the controller and for the tests proving it.
 *
 * <p>
 * The request needs a blocking REST input, a DTO topology on both entities
 * because it carries their request records, a child that saves, a property
 * naming the parent that is nullable because a child in the request names no
 * parent - it takes the one being created - and a child whose domain holds its
 * parent as the parent's domain type, so the parent can be built from the stored
 * one.
 * </p>
 *
 * {@snippet :
 *
 * String unserved = ChildrenCreationRequirements.unserved(metadata, parentProperty, creation);
 *
 * if (unserved.isEmpty()) {
 *
 *     // the child's stack serves POST /parents/with-children
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenCreationRequirements {

    private ChildrenCreationRequirements() {

        // Not instantiable
    }

    /**
     * Returns why the child's stack cannot serve the creation, or an empty
     * string when it can.
     *
     * @param  metadata the child entity metadata.
     * @param  parent   the child's property naming the parent.
     * @param  creation what the parent declared.
     * @return          the reason, or an empty string.
     */
    public static String unserved(
        final EntityMetadata metadata, final PropertyDescriptor parent, final ChildrenCreation creation) {

        return Stream
            .of(transport(metadata), dtos(metadata, creation), saves(metadata), nullable(parent),
                held(metadata, parent, creation), ordered(metadata, parent))
            .flatMap(Optional::stream)
            .findFirst()
            .orElse("");
    }

    /**
     * Returns why a command line or a message cannot create the parent with its
     * children, or an empty string when it can.
     *
     * <p>
     * A command rebuilds the parent itself and checks it as a create, but the
     * child's stack cannot see the parent's restricted fields to check them, so a
     * parent restricting any is left to its own surfaces rather than written
     * unchecked.
     * </p>
     *
     * @param  creation what the parent declared.
     * @return          the reason, or an empty string.
     */
    public static String unservedCommand(final ChildrenCreation creation) {

        if (creation.parentRestricted()) {

            return "its parent "
                + creation.parentSource().simpleName()
                + " restricts the writing of a field, which a command could not check from here.";
        }
        return "";
    }

    private static Optional<String> transport(final EntityMetadata metadata) {

        if (metadata.adapterPlan().hasReactiveRestInput()) {

            return Optional.of(
                "it needs a blocking REST input, and the reactive stack does not offer " + "creation with children.");
        }

        if (!metadata.adapterPlan().hasRestInput()) {

            return Optional.of("it needs a blocking REST input.");
        }
        return Optional.empty();
    }

    private static Optional<String> dtos(final EntityMetadata metadata, final ChildrenCreation creation) {

        if (creation.parentTypology().isSame() || metadata.naming().dtoTypology().isSame()) {

            return Optional.of("both entities need @GenerateDto, since the request carries their request records.");
        }
        return Optional.empty();
    }

    private static Optional<String> saves(final EntityMetadata metadata) {

        if (metadata.operations().hasSave()) {

            return Optional.empty();
        }
        return Optional.of("it generates no save.");
    }

    private static Optional<String> nullable(final PropertyDescriptor parent) {

        if (parent.isNullable()) {

            return Optional.empty();
        }
        return Optional.of(parent.fieldName() + " must be @Nullable, since a child in the request names no parent.");
    }

    static Optional<String> ordered(final EntityMetadata metadata, final PropertyDescriptor parent) {

        final String orderBy = parent.relationship().inverseReads().orderBy();

        if (orderBy.isEmpty()) {

            return Optional.empty();
        }
        return metadata.properties()
            .stream()
            .filter(property -> property.fieldName().equals(orderBy))
            .findFirst()
            .map(order -> orderingProblem(order, orderBy))
            .orElseGet(() -> Optional.of("orderBy names " + orderBy + ", which is not one of its properties."));
    }

    private static Optional<String> orderingProblem(final PropertyDescriptor order, final String orderBy) {

        if (!isInteger(order.type())) {

            return Optional.of(orderBy + " orders the children, so it must be an int, Integer, long or Long.");
        }

        if (!order.type().isPrimitive() && !order.isNullable()) {

            return Optional
                .of(orderBy + " must be @Nullable or primitive, since a child in the request leaves it out.");
        }
        return Optional.empty();
    }

    /**
     * Returns whether the property type holds the index a child is stored with.
     *
     * @param  type the property type.
     * @return      whether it is an {@code int}, {@code Integer}, {@code long} or {@code Long}.
     */
    public static boolean isInteger(final TypeName type) {

        return TypeName.INT.box().equals(type.box()) || TypeName.LONG.box().equals(type.box());
    }

    private static Optional<String> held(
        final EntityMetadata metadata, final PropertyDescriptor parent, final ChildrenCreation creation) {

        return held(metadata, parent, creation.parentTypology().domainTypeOr(creation.parentSource()));
    }

    static Optional<String> held(
        final EntityMetadata metadata, final PropertyDescriptor parent, final TypeName parentModel) {

        final TypeName heldAs = DomainReferences.domainFieldType(metadata, parent);

        if (heldAs.equals(parentModel)) {

            return Optional.empty();
        }
        return Optional.of(parent.fieldName()
            + " is held as "
            + heldAs
            + " rather than as "
            + parentModel
            + ", so its parent cannot be built from the stored one.");
    }
}
