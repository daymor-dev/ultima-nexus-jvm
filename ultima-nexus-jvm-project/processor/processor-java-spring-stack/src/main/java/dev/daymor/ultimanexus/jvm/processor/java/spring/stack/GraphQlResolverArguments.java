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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlRelationshipNames;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSchemaRenderer;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;

/**
 * How a generated GraphQL resolver takes its arguments, and how a mutation
 * assembles its model from them.
 *
 * <p>
 * Split from {@link GraphQlControllerClassGenerator}, which decides which
 * resolver methods exist; this decides what each binds and builds.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GraphQlControllerClassGenerator
 * @since  0.9.0
 */
final class GraphQlResolverArguments {

    /** The local variable holding the assembled model. */
    static final String MODEL = "model";

    /** The mutation payload argument name. */
    private static final String INPUT = "input";

    /** The local variable holding the model builder. */
    private static final String MODEL_BUILDER = "builder";

    /** JavaPoet format copying one field of the bound input onto the model builder. */
    private static final String COPY_INPUT_FIELD = "$N.$N($N.$N())";

    private GraphQlResolverArguments() {

        // Not instantiable
    }

    /**
     * Declares the mutation payload as the generated
     * {@code {Entity}GraphQlInput}, typed like the entity's fields.
     *
     * <p>
     * The entity itself cannot be the binding target: it is built through a
     * builder and has no public constructor for the engine to instantiate.
     * Binding a typed class instead of the raw argument map is what makes
     * the engine convert each value — a string into a {@code UUID}, an enum
     * constant or a timestamp, an {@code Int} into a {@code Short} — where a
     * cast of the map's value would fail at runtime.
     * </p>
     *
     * @param  surface the entity's GraphQL surface.
     * @return         the payload parameter.
     */
    static ParameterSpec inputArgument(final GraphQlSurface surface) {

        return ParameterSpec.builder(surface.inputClassName(), INPUT)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(GraphQlStackClassNames.ARGUMENT)
            .build();
    }

    /**
     * Assembles the model from the bound input, into the {@link #MODEL}
     * local.
     *
     * @param method     the mutation being built.
     * @param surface    the entity's GraphQL surface.
     * @param entityType the model type.
     * @param idArgument the identifier argument to carry onto the model, or
     *                   {@code null} for a create.
     */
    static void appendBuild(
        final MethodSpec.Builder method, final GraphQlSurface surface, final ClassName entityType,
        final @Nullable String idArgument) {

        method.addStatement("final $T.Builder $N = $T.builder()", entityType, MODEL_BUILDER, entityType);

        if (idArgument != null) {

            // The framework's update reads the identifier from the model, so passing it only as a separate
            // argument would fail with "Can't update without an ID".
            method.addStatement("$N.id($N)", MODEL_BUILDER, idArgument);
        }

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            final String field = property.fieldName();

            // An omitted field arrives as null, which a primitive component cannot take; leaving it unset keeps
            // the builder's default rather than failing the mutation on unboxing.
            if (property.type().isPrimitive()) {

                method.beginControlFlow("if ($N.$N() != null)", INPUT, field)
                    .addStatement(COPY_INPUT_FIELD, MODEL_BUILDER, field, INPUT, field)
                    .endControlFlow();
            } else {

                method.addStatement(COPY_INPUT_FIELD, MODEL_BUILDER, field, INPUT, field);
            }
        }
        appendRelationshipLinks(method, surface);
        method.addStatement("final $T $N = $N.build()", entityType, MODEL, MODEL_BUILDER);
    }

    /**
     * Resolves each to-one link from the identifier argument that
     * accompanies the payload.
     *
     * <p>
     * The key arrives as its own {@code @Argument} rather than inside the
     * payload map so the engine coerces the {@code ID} into the target's
     * real identifier type — which is what lets an entity keyed by
     * something other than a UUID be linked just as well. An omitted key
     * leaves the link untouched rather than clearing it, so a caller can
     * update one field without restating the whole object.
     * </p>
     *
     * @param method  the mutation being built.
     * @param surface the entity's GraphQL surface.
     */
    private static void appendRelationshipLinks(final MethodSpec.Builder method, final GraphQlSurface surface) {

        for (final PropertyDescriptor property: surface.batchedRelationships()) {

            if (Objects.requireNonNull(property.relationship()).isCollection()) {

                continue;
            }
            final String field = property.fieldName();
            final String key = field + GraphQlSchemaRenderer.ID_SUFFIX;

            method.addParameter(nullableArgument(surface.metadata().boxedIdType(), key))
                .beginControlFlow("if ($N != null)", key)
                .addStatement("$N.$N($N.findById($N))", MODEL_BUILDER, field,
                    GraphQlRelationshipNames.loaderField(property), key)
                .endControlFlow();
        }
    }

    /**
     * Declares a required resolver argument.
     *
     * @param  type the argument type.
     * @param  name the argument name, in both the schema and the resolver.
     * @return      the parameter.
     */
    static ParameterSpec argument(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(GraphQlStackClassNames.ARGUMENT)
            .build();
    }

    /**
     * Declares an optional resolver argument.
     *
     * @param  type the argument type.
     * @param  name the argument name, in both the schema and the resolver.
     * @return      the parameter.
     */
    static ParameterSpec nullableArgument(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name)
            .addModifiers(Modifier.FINAL)
            .addAnnotation(GraphQlStackClassNames.ARGUMENT)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .build();
    }
}
