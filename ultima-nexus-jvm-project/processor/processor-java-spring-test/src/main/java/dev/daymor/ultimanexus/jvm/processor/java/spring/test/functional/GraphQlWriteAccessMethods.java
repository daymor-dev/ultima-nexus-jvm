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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlSurface;

/**
 * Emits the {@code FTGraphQlWriteTest} accessors on a generated
 * {@code {Entity}GraphQlFT} whose create mutation and by-id read are both
 * published.
 *
 * <p>
 * The suite writes a row with a sample in every field the mutation input
 * publishes — required or not — and reads it back by id. An identifier, an
 * enum constant or a timestamp crosses the input as a string, so this is
 * what proves the mutation converts each back to the entity's field type.
 * Text-like fields (strings, identifiers, enum constants) are compared with
 * what was sent; every other field is checked for having been stored, since
 * a number or a timestamp may be rendered differently from how it was
 * written.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EntityGraphQlFunctionalTestEmitter
 * @since  0.9.0
 */
final class GraphQlWriteAccessMethods {

    /** The field types whose rendering reads back exactly as written. */
    private static final Set<TypeName> TEXT_TYPES = Set.of(ClassName.get(String.class), ClassName.get(UUID.class));

    private GraphQlWriteAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the write suite applies to the entity.
     *
     * @param  surface the entity's GraphQL surface.
     * @return         {@code true} when the suite is mixed in.
     */
    static boolean applies(final GraphQlSurface surface) {

        return GraphQlSeedSupport.creatable(surface)
            && surface.carries(GraphQlOperation.FIND_BY_ID)
            && written(surface).isPresent();
    }

    /**
     * Adds the suite's accessors to the builder.
     *
     * @param typeBuilder the generated suite.
     * @param surface     the entity's GraphQL surface.
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final GraphQlSurface surface) {

        final Map<String, String> written = written(surface).orElseThrow();
        final List<String> parts = new ArrayList<>();
        final CodeBlock.Builder fields = CodeBlock.builder();
        final CodeBlock.Builder exact = CodeBlock.builder();

        for (final Map.Entry<String, String> field: written.entrySet()) {

            parts.add(field.getKey() + GraphQlSeedSupport.NAME_SEPARATOR + field.getValue());
            fields.add(separator(fields)).add("$S", field.getKey());
            addExact(exact, field.getKey(), field.getValue(), surface);
        }
        typeBuilder.addMethod(GraphQlSeedSupport.stringGetter("getByIdFieldName", surface.queryFieldName()))
            .addMethod(GraphQlSeedSupport.stringGetter("graphQlWriteInput",
                "{ " + String.join(GraphQlSeedSupport.FIELD_SEPARATOR, parts) + " }"))
            .addMethod(override("writtenFields", ParameterizedTypeName.get(List.class, String.class))
                .addStatement("return $T.of($L)", List.class, fields.build())
                .build())
            .addMethod(
                override("exactlyWrittenValues", ParameterizedTypeName.get(Map.class, String.class, String.class))
                    .addStatement("return $T.ofEntries($L)", Map.class, exact.build())
                    .build());

        if (surface.carries(GraphQlOperation.UPDATE_BY_ID)) {

            typeBuilder.addSuperinterface(GraphQlTestClassNames.FT_GRAPHQL_UPDATE_TEST)
                .addMethod(GraphQlSeedSupport.stringGetter("getUpdateMutationName", "update" + surface.typeName()));
        }
    }

    /**
     * Returns the sample literal of every field the input publishes, in
     * order, or nothing when a required field has no sample or nothing can
     * be written.
     *
     * @param  surface the entity's GraphQL surface.
     * @return         the sample literal by field name, or empty.
     */
    private static Optional<Map<String, String>> written(final GraphQlSurface surface) {

        final Map<String, String> written = new LinkedHashMap<>();

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            final String value = GraphQlSeedSupport.sample(surface, property);

            if (value != null) {

                written.put(property.fieldName(), value);
            } else if (!property.isNullable()) {

                return Optional.empty();
            }
        }

        if (written.isEmpty()) {

            return Optional.empty();
        }
        return Optional.of(written);
    }

    private static void addExact(
        final CodeBlock.Builder exact, final String field, final String literal, final GraphQlSurface surface) {

        final PropertyDescriptor property = propertyNamed(surface, field);

        if (property.isEnum() || TEXT_TYPES.contains(property.type())) {

            exact.add(separator(exact)).add("$T.entry($S, $S)", Map.class, field, unquoted(literal));
        }
    }

    private static PropertyDescriptor propertyNamed(final GraphQlSurface surface, final String field) {

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            if (property.fieldName().equals(field)) {

                return property;
            }
        }
        throw new IllegalArgumentException("no published field " + field);
    }

    // The sample of a text-like field is a JSON string literal; the value that reads back is its content.
    private static String unquoted(final String literal) {

        return literal.substring(1, literal.length() - 1);
    }

    private static String separator(final CodeBlock.Builder block) {

        if (block.isEmpty()) {

            return "";
        }
        return GraphQlSeedSupport.FIELD_SEPARATOR;
    }

    private static MethodSpec.Builder override(final String name, final TypeName returnType) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType);
    }
}
