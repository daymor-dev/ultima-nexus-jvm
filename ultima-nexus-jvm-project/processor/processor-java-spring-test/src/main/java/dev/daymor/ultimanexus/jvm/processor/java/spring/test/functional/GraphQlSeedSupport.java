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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;

/**
 * What the generated GraphQL suites that write their own rows share: how a
 * row is written through the create mutation, and the accessors that name
 * the mutations.
 *
 * <p>
 * A row can be written only when nothing it requires is out of the create
 * mutation's reach: no required to-one link, since a link names an existing
 * row the suite does not have, and a sample value for every other required
 * field.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GraphQlFilterAccessMethods
 * @see    GraphQlWriteAccessMethods
 * @since  0.9.0
 */
final class GraphQlSeedSupport {

    /** Separates two fields of an input literal. */
    static final String FIELD_SEPARATOR = ", ";

    /** Separates a field name from its value in an input literal. */
    static final String NAME_SEPARATOR = ": ";

    private GraphQlSeedSupport() {

        // Not instantiable
    }

    /**
     * Returns whether a row of the entity can be written through its create
     * mutation at all.
     *
     * @param  surface the entity's GraphQL surface.
     * @return         {@code true} when the mutation is published and no
     *                 required link has to be set.
     */
    static boolean creatable(final GraphQlSurface surface) {

        return surface.carries(GraphQlOperation.SAVE) && !hasRequiredLink(surface);
    }

    /**
     * Returns a property's sample value as a GraphQL literal.
     *
     * <p>
     * A JSON scalar literal is also a GraphQL one, and the input publishes an
     * enum, an identifier or a timestamp as a string, so the sample the REST
     * suites send is the one the mutation takes.
     * </p>
     *
     * @param  surface  the entity's GraphQL surface.
     * @param  property the property.
     * @return          the literal, or {@code null} when the type has no
     *                  sample.
     */
    static @Nullable String sample(final GraphQlSurface surface, final PropertyDescriptor property) {

        return FtSampleValue.jsonValue(property, surface.metadata().propertyCatalog());
    }

    /**
     * Adds the accessors naming the create mutation and, when published, the
     * delete mutation.
     *
     * @param typeBuilder the generated suite.
     * @param surface     the entity's GraphQL surface.
     */
    static void addMutationNames(final TypeSpec.Builder typeBuilder, final GraphQlSurface surface) {

        typeBuilder.addMethod(stringGetter("getCreateMutationName", "create" + surface.typeName()));

        if (surface.carries(GraphQlOperation.DELETE_BY_ID)) {

            typeBuilder.addMethod(stringGetter("getDeleteMutationName", "delete" + surface.typeName()));
        }
    }

    /**
     * Returns an override answering a constant string.
     *
     * @param  name  the accessor name.
     * @param  value the value it answers.
     * @return       the override.
     */
    static MethodSpec stringGetter(final String name, final String value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", value)
            .build();
    }

    private static boolean hasRequiredLink(final GraphQlSurface surface) {

        for (final PropertyDescriptor property: surface.metadata().properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && !relationship.isCollection() && !property.isNullable()) {

                return true;
            }
        }
        return false;
    }
}
