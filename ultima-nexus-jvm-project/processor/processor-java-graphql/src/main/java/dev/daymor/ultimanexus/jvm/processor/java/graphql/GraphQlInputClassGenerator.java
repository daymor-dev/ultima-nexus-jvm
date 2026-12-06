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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.Objects;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the {@code {Entity}GraphQlInput} class a mutation's
 * {@code input} argument binds to.
 *
 * <p>
 * A GraphQL input carries only what its scalars can express: an
 * identifier, an enum constant or a timestamp arrives as a string, and a
 * small integer as an {@code Int}. Binding the argument to a class typed
 * like the entity hands that conversion to the GraphQL engine's argument
 * binder, which converts every field through its conversion service — the
 * same way the REST transport's JSON reader turns a string into a
 * {@code UUID}. A value that does not convert fails the mutation as an
 * invalid argument instead of reaching the entity as the wrong type.
 * </p>
 *
 * <p>
 * The class has one component per field of the schema's
 * {@code {Type}Input}, all nullable because a GraphQL input field may be
 * omitted. It is a plain class with a single constructor rather than a
 * record only because the code generator has no record support; the
 * binder treats both alike, through that constructor.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new GraphQlInputClassGenerator(metadata, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaRenderer
 * @since  0.9.0
 */
public final class GraphQlInputClassGenerator {

    /** JavaPoet format assigning a constructor parameter to its field. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The entity whose mutation payload the class carries. */
    private final GraphQlSurface surface;

    /** The canonical processor name forwarded to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator for the given entity.
     *
     * @param metadata      the entity metadata.
     * @param processorName the canonical processor name for
     *                      {@code @Generated}.
     */
    public GraphQlInputClassGenerator(final EntityMetadata metadata, final String processorName) {

        this.surface = new GraphQlSurface(Objects.requireNonNull(metadata, "metadata"));
        this.processorName = Objects.requireNonNull(processorName, "processorName");
    }

    /**
     * Returns whether the entity publishes a mutation that takes the input.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the class is generated.
     */
    public static boolean applies(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasGraphQlInput() && new GraphQlSurface(metadata).hasAnyWrite();
    }

    /**
     * Generates the input class.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final ClassName type = surface.inputClassName();
        final TypeSpec.Builder input = TypeSpec.classBuilder(type)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", processorName).build());
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final PropertyDescriptor property: surface.scalarProperties()) {

            final String name = property.fieldName();
            final TypeName fieldType = property.type().box();
            input.addField(FieldSpec.builder(fieldType, name, Modifier.PRIVATE, Modifier.FINAL)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build());
            constructor.addParameter(ParameterSpec.builder(fieldType, name)
                .addModifiers(Modifier.FINAL)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build()).addStatement(ASSIGN_FIELD, name, name);
            input.addMethod(MethodSpec.methodBuilder(name)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .returns(fieldType)
                .addStatement("return $N", name)
                .build());
        }
        input.addMethod(constructor.build());
        return JavaFile.builder(type.packageName(), input.build()).indent("    ").skipJavaLangImports(true).build();
    }
}
