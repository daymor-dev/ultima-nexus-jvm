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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates an {@code @Embeddable} key class for entities with a
 * composite identifier (2+ {@code @CompositeKey} fields).
 *
 * <p>
 * The generated class includes:
 * </p>
 * <ul>
 * <li>{@code @Embeddable} annotation</li>
 * <li>{@code @Column} on each field with snake_case naming</li>
 * <li>No-arg and all-args constructors</li>
 * <li>Getters for each component</li>
 * <li>{@code equals()}, {@code hashCode()},
 * {@code Serializable}</li>
 * </ul>
 *
 * <p>
 * A single-component strongly-typed id ({@code @Id(stronglyTyped =
 * true)}) is a distinct shape — it is emitted as an
 * {@code @Embeddable} record by
 * {@link StronglyTypedIdEmbeddableGenerator} so the identifier
 * serializes flat on the wire — and does not flow through this
 * multi-component generator.
 * </p>
 *
 * {@snippet :
 *
 * List<KeyComponent> composite = List.of(new KeyComponent("tenantId", TypeName.get(String.class)),
 *     new KeyComponent("companyId", TypeName.get(UUID.class)));
 *
 * CompositeKeyClassGenerator generator
 *     = new CompositeKeyClassGenerator("com.example", "TenantCompany", composite, "proc.Name");
 *
 * JavaFile keyFile = generator.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CompositeKeyClassGenerator {

    /** JPA annotation package. */
    private static final String JPA = "jakarta.persistence";

    /** {@code @Embeddable}. */
    private static final ClassName EMBEDDABLE = ClassName.get(JPA, "Embeddable");

    /** {@code @Column}. */
    private static final ClassName COLUMN = ClassName.get(JPA, "Column");

    /** Suffix for the composite key class. */
    private static final String COMPOSITE_SUFFIX = "Id";

    /** The annotation member {@code "name"}. */
    private static final String NAME_MEMBER = "name";

    /** The annotation member {@code "value"}. */
    private static final String VALUE_MEMBER = "value";

    /** JavaPoet field assignment pattern. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** JavaPoet return-field pattern. */
    private static final String RETURN_FIELD = "return $N";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** The package name for generated classes. */
    private final String packageName;

    /** The entity simple name. */
    private final String entityName;

    /** The key components. */
    private final List<KeyComponent> components;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new composite key class generator.
     *
     * {@snippet :
     *
     * CompositeKeyClassGenerator gen
     *     = new CompositeKeyClassGenerator("com.example", "TenantCompany", components, "proc.Name");
     * }
     *
     * @param packageName   the package for the generated class
     * @param entityName    the entity simple name
     * @param components    the key components (2+ required)
     * @param processorName the processor canonical name
     */
    public CompositeKeyClassGenerator(
        final String packageName, final String entityName, final List<KeyComponent> components,
        final String processorName) {

        this.packageName = packageName;
        this.entityName = entityName;
        this.components = List.copyOf(components);
        this.processorName = processorName;
    }

    /**
     * Generates the {@code @Embeddable} key class.
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final String keyName = generatedSimpleName();
        final ClassName keyType = ClassName.get(packageName, keyName);
        final ParameterizedTypeName comparableType
            = ParameterizedTypeName.get(ClassName.get(Comparable.class), keyType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(keyName)
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(Serializable.class)
            .addSuperinterface(comparableType)
            .addAnnotation(EMBEDDABLE)
            .addAnnotation(generatedAnnotation());

        addSerialVersionUid(builder, keyName);

        for (final KeyComponent component: components) {

            addColumnField(builder, component);
        }

        builder.addMethod(MethodSpec.constructorBuilder().build());
        addAllArgsConstructor(builder);

        for (final KeyComponent component: components) {

            addGetter(builder, component);
        }

        addEquals(builder, keyName);
        addHashCode(builder);
        addCompareTo(builder, keyName);

        return JavaFile.builder(packageName, builder.build()).indent(INDENT).skipJavaLangImports(true).build();
    }

    /**
     * Returns the generated key class name.
     *
     * @return the key class name
     */
    public ClassName keyClassName() {

        return ClassName.get(packageName, generatedSimpleName());
    }

    private String generatedSimpleName() {

        return entityName + COMPOSITE_SUFFIX;
    }

    private static void addColumnField(final TypeSpec.Builder builder, final KeyComponent component) {

        final FieldSpec.Builder fieldBuilder
            = FieldSpec.builder(component.type(), component.fieldName(), Modifier.PRIVATE)
                .addAnnotation(AnnotationSpec.builder(COLUMN)
                    .addMember(NAME_MEMBER, "$S", NamingConventions.toSnakeCase(component.fieldName()))
                    .addMember("nullable", "false")
                    .build());
        builder.addField(fieldBuilder.build());
    }

    private void addAllArgsConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder ctor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        for (final KeyComponent component: components) {

            ctor.addParameter(component.type(), component.fieldName());
            ctor.addStatement(FIELD_ASSIGN, component.fieldName(), component.fieldName());
        }
        builder.addMethod(ctor.build());
    }

    private static void addGetter(final TypeSpec.Builder builder, final KeyComponent component) {

        builder.addMethod(MethodSpec.methodBuilder("get" + NamingConventions.capitalize(component.fieldName()))
            .addModifiers(Modifier.PUBLIC)
            .returns(component.type())
            .addStatement(RETURN_FIELD, component.fieldName())
            .build());
    }

    private void addEquals(final TypeSpec.Builder builder, final String className) {

        final String fieldComparisons = components.stream()
            .map(c -> "$T.equals(" + c.fieldName() + ", other." + c.fieldName() + ")")
            .collect(Collectors.joining(" && "));

        final Object[] args = components.stream().map(c -> (Object) Objects.class).toArray();

        builder.addMethod(MethodSpec.methodBuilder("equals")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(Object.class, "obj")
            .beginControlFlow("if (this == obj)")
            .addStatement("return true")
            .endControlFlow()
            .beginControlFlow("if (!(obj instanceof final $L other))", className)
            .addStatement("return false")
            .endControlFlow()
            .addStatement("return " + fieldComparisons, args)
            .build());
    }

    private void addHashCode(final TypeSpec.Builder builder) {

        final String fieldNames = components.stream().map(KeyComponent::fieldName).collect(Collectors.joining(", "));

        builder.addMethod(MethodSpec.methodBuilder("hashCode")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addStatement("return $T.hash(" + fieldNames + ")", Objects.class)
            .build());
    }

    private void addCompareTo(final TypeSpec.Builder builder, final String className) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("compareTo")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(int.class)
            .addParameter(ClassName.get(packageName, className), "other");

        for (int i = 0; i < components.size(); i++) {

            final KeyComponent component = components.get(i);
            final String field = component.fieldName();

            if (i < components.size() - 1) {

                method.addStatement("int cmp = this.$N.compareTo(other.$N)", field, field);
                method.beginControlFlow("if (cmp != 0)");
                method.addStatement("return cmp");
                method.endControlFlow();
            } else {

                method.addStatement("return this.$N.compareTo(other.$N)", field, field);
            }
        }
        builder.addMethod(method.build());
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", processorName)
            .build();
    }

    private static void addSerialVersionUid(final TypeSpec.Builder builder, final String className) {

        builder.addField(
            FieldSpec.builder(long.class, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
                .addAnnotation(Serial.class)
                .initializer("$LL", (long) className.hashCode())
                .build());
    }

    /**
     * A single component of a composite or strongly-typed key.
     *
     * @param fieldName the field name (camelCase)
     * @param type      the field type
     */
    public record KeyComponent(String fieldName, TypeName type) {}
}
