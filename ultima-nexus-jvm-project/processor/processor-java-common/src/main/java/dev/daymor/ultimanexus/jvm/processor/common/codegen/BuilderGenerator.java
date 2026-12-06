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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.TypeVariableName;
import com.squareup.javapoet.WildcardTypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Generates a builder pattern (with {@code toBuilder} support)
 * for entity classes produced by annotation processors.
 *
 * <p>
 * Supports three modes following the Lombok
 * {@code @SuperBuilder} pattern with two generic type
 * parameters ({@code C} for the entity, {@code B} for the
 * builder self-type):
 * </p>
 * <ul>
 * <li>{@link Mode#FLAT} — standalone entity with a simple
 * {@code Builder} inner class (no generics).</li>
 * <li>{@link Mode#PARENT} — inheritance root with abstract
 * {@code Builder&lt;C, B&gt;} and private
 * {@code BuilderImpl}.</li>
 * <li>{@link Mode#CHILD} — child entity with abstract
 * {@code Builder&lt;C, B&gt;} extending parent's builder
 * and private {@code BuilderImpl}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // Standalone entity
 * BuilderGenerator gen = BuilderGenerator.flat(entityName, idType, props);
 *
 * // Parent entity (inheritance root)
 * BuilderGenerator gen = BuilderGenerator.parent(entityName, idType, props);
 *
 * // Child entity
 * BuilderGenerator gen = BuilderGenerator.child(entityName, idType, childProps, parentEntityName, parentProps);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.GodClass"
})
public final class BuilderGenerator {

    /** The name of the abstract builder class. */
    private static final String BUILDER_NAME = "Builder";

    /** The suffix for the private concrete impl. */
    private static final String BUILDER_IMPL_SUFFIX = "BuilderImpl";

    /** JavaPoet statement for field assignment. */
    private static final String ASSIGN_FIELD = "this.$L = $L";

    /** JavaPoet statement for returning self. */
    private static final String RETURN_SELF = "return self()";

    /** JavaPoet statement for returning this. */
    private static final String RETURN_THIS = "return this";

    /** Self-type variable name. */
    private static final String SELF_VAR = "B";

    /** Entity type variable name. */
    private static final String ENTITY_VAR = "C";

    /** The name of the self() method. */
    private static final String SELF_METHOD = "self";

    /** The name of the build() method. */
    private static final String BUILD_METHOD = "build";

    /** The {@code java.util} package. */
    private static final String JAVA_UTIL = "java.util";

    /** {@code java.util.Set}. */
    private static final ClassName SET_CLASS = ClassName.get(JAVA_UTIL, "Set");

    /** {@code java.util.List}. */
    private static final ClassName LIST_CLASS = ClassName.get(JAVA_UTIL, "List");

    /** {@code java.util.LinkedHashSet}. */
    private static final ClassName LINKED_HASH_SET = ClassName.get(JAVA_UTIL, "LinkedHashSet");

    /** {@code java.util.ArrayList}. */
    private static final ClassName ARRAY_LIST = ClassName.get(JAVA_UTIL, "ArrayList");

    /** Return-new statement pattern. */
    private static final String RETURN_NEW_STMT = "return new $T($L)";

    /** Chain fragment for field copy. */
    private static final String CHAIN_THIS_FIELD = "\n    .$L(this.$L)";

    /** The mode. */
    private final Mode mode;

    /** The entity class name. */
    private final ClassName entityClassName;

    /** The ID type. */
    private final TypeName idType;

    /** Own properties (child-only for CHILD). */
    private final List<PropertyDescriptor> properties;

    /** Parent entity class name (CHILD only). */
    private final @Nullable ClassName parentEntityClassName;

    /** Parent's non-ID properties (CHILD only). */
    private final List<PropertyDescriptor> parentProperties;

    private BuilderGenerator(
        final Mode mode, final ClassName entityClassName, final TypeName idType,
        final List<PropertyDescriptor> properties, final @Nullable ClassName parentEntityClassName,
        final List<PropertyDescriptor> parentProperties) {

        this.mode = mode;
        this.entityClassName = entityClassName;
        this.idType = idType;
        this.properties = List.copyOf(properties);
        this.parentEntityClassName = parentEntityClassName;
        this.parentProperties = List.copyOf(parentProperties);
    }

    /**
     * Creates a FLAT-mode generator.
     *
     * @param  entityClassName the entity class name
     * @param  idType          the ID type
     * @param  properties      the properties (excluding id)
     * @return                 a FLAT-mode generator
     */
    public static BuilderGenerator flat(
        final ClassName entityClassName, final TypeName idType, final List<PropertyDescriptor> properties) {

        return new BuilderGenerator(Mode.FLAT, entityClassName, idType, properties, null, List.of());
    }

    /**
     * Creates a PARENT-mode generator.
     *
     * @param  entityClassName the entity class name
     * @param  idType          the ID type
     * @param  properties      the properties (excluding id)
     * @return                 a PARENT-mode generator
     */
    public static BuilderGenerator parent(
        final ClassName entityClassName, final TypeName idType, final List<PropertyDescriptor> properties) {

        return new BuilderGenerator(Mode.PARENT, entityClassName, idType, properties, null, List.of());
    }

    /**
     * Creates a CHILD-mode generator.
     *
     * @param  entityClassName       the child entity class name
     * @param  idType                the ID type
     * @param  childProperties       the child-only properties
     * @param  parentEntityClassName the parent entity class name
     * @param  parentProperties      the parent properties
     * @return                       a CHILD-mode generator
     */
    public static BuilderGenerator child(
        final ClassName entityClassName, final TypeName idType, final List<PropertyDescriptor> childProperties,
        final ClassName parentEntityClassName, final List<PropertyDescriptor> parentProperties) {

        return new BuilderGenerator(Mode.CHILD, entityClassName, idType, childProperties, parentEntityClassName,
            parentProperties);
    }

    /**
     * Returns the abstract builder class name for use in
     * generated code references.
     *
     * @return the abstract builder simple name
     */
    public String abstractBuilderSimpleName() {

        if (mode == Mode.FLAT) {

            return BUILDER_NAME;
        }
        return entityClassName.simpleName() + BUILDER_NAME;
    }

    /**
     * Builds the all-args constructor.
     *
     * @return the constructor spec
     */
    public MethodSpec buildAllArgsConstructor() {

        final Modifier access;

        if (mode == Mode.PARENT) {

            access = Modifier.PROTECTED;
        } else {

            access = Modifier.PRIVATE;
        }
        final MethodSpec.Builder ctor = MethodSpec.constructorBuilder()
            .addModifiers(access)
            .addParameter(buildParameter(idType, "id", true))
            .addStatement(ASSIGN_FIELD, "id", "id");

        for (final PropertyDescriptor property: allProperties()) {

            ctor.addParameter(buildParameter(property.type(), property.fieldName(), property.isNullable()))
                .addStatement(ASSIGN_FIELD, property.fieldName(), property.fieldName());
        }
        return ctor.build();
    }

    /**
     * Builds the child all-args constructor with super() call.
     *
     * @return the child constructor spec
     */
    public MethodSpec buildChildAllArgsConstructor() {

        final MethodSpec.Builder ctor = MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE);

        ctor.addParameter(buildParameter(idType, "id", true));

        final List<CodeBlock> superArgs = new ArrayList<>();
        superArgs.add(CodeBlock.of("id"));

        for (final PropertyDescriptor parentProp: parentProperties) {

            ctor.addParameter(buildParameter(parentProp.type(), parentProp.fieldName(), parentProp.isNullable()));
            superArgs.add(CodeBlock.of("$L", parentProp.fieldName()));
        }
        ctor.addStatement("super($L)", CodeBlock.join(superArgs, ", "));

        for (final PropertyDescriptor childProp: properties) {

            ctor.addParameter(buildParameter(childProp.type(), childProp.fieldName(), childProp.isNullable()))
                .addStatement(ASSIGN_FIELD, childProp.fieldName(), childProp.fieldName());
        }
        return ctor.build();
    }

    /**
     * Builds the static {@code builder()} factory.
     *
     * @return the builder factory method
     */
    public MethodSpec buildBuilderMethod() {

        final TypeName returnType = publicBuilderReturnType();
        final ClassName implType = implClassName();

        return MethodSpec.methodBuilder("builder")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(returnType)
            .addStatement("return new $T()", implType)
            .build();
    }

    /**
     * Builds the instance {@code toBuilder()} method.
     *
     * @return the toBuilder method
     */
    public MethodSpec buildToBuilderMethod() {

        final TypeName returnType = publicBuilderReturnType();
        final ClassName implType = implClassName();

        final CodeBlock.Builder chain = CodeBlock.builder().add("return new $T()\n    .id(getId())", implType);

        if (mode == Mode.CHILD) {

            for (final PropertyDescriptor parentProp: parentProperties) {

                final String getter = toGetterName(parentProp);
                chain.add("\n    .$L($L())", parentProp.fieldName(), getter);
            }
        }

        final List<PropertyDescriptor> ownProps;

        if (mode == Mode.CHILD) {

            ownProps = properties;
        } else {

            ownProps = allProperties();
        }

        for (final PropertyDescriptor property: ownProps) {

            chain.add(CHAIN_THIS_FIELD, property.fieldName(), property.fieldName());
        }

        return MethodSpec.methodBuilder("toBuilder")
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addStatement(chain.build())
            .build();
    }

    /**
     * Builds the builder inner type(s).
     *
     * <p>
     * For {@link Mode#FLAT}, returns one simple
     * {@code Builder} class.
     * For {@link Mode#PARENT} and {@link Mode#CHILD},
     * returns an abstract builder and a private impl.
     * </p>
     *
     * @return the builder type specs
     */
    public List<TypeSpec> buildBuilderTypes() {

        return switch (mode) {

            case FLAT -> List.of(buildFlatBuilder());
            case PARENT -> buildHierarchicalBuilder(null);
            case CHILD -> buildHierarchicalBuilder(parentEntityClassName);
        };
    }

    private TypeSpec buildFlatBuilder() {

        final ClassName builderType = entityClassName.nestedClass(BUILDER_NAME);

        final TypeSpec.Builder cls
            = TypeSpec.classBuilder(BUILDER_NAME).addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL);

        addIdField(cls, Modifier.PRIVATE);
        addPropertyFields(cls, properties, Modifier.PRIVATE);
        cls.addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build());
        addIdSetter(cls, builderType, false);
        addPropertySetters(cls, builderType, properties, false);
        cls.addMethod(buildBuildMethod(allProperties()));

        return cls.build();
    }

    private List<TypeSpec> buildHierarchicalBuilder(final @Nullable ClassName parentEntity) {

        final String abstractName = abstractBuilderSimpleName();
        final String implName = entityClassName.simpleName() + BUILDER_IMPL_SUFFIX;

        final ClassName abstractType = entityClassName.nestedClass(abstractName);
        final ClassName implType = entityClassName.nestedClass(implName);

        final TypeVariableName entityVar = TypeVariableName.get(ENTITY_VAR, entityClassName);
        final TypeVariableName selfVar = TypeVariableName.get(SELF_VAR,
            ParameterizedTypeName.get(abstractType, TypeVariableName.get(ENTITY_VAR), TypeVariableName.get(SELF_VAR)));

        final TypeSpec.Builder abstractBuilder = TypeSpec.classBuilder(abstractName)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.ABSTRACT)
            .addTypeVariable(entityVar)
            .addTypeVariable(selfVar);

        if (parentEntity != null) {

            final ClassName parentAbstractBuilder = parentEntity.nestedClass(parentEntity.simpleName() + BUILDER_NAME);
            abstractBuilder.superclass(ParameterizedTypeName.get(parentAbstractBuilder, entityVar, selfVar));
        } else {

            // PARENT mode: id field + setter is inherited by children, so it lives on the abstract builder
            addIdField(abstractBuilder, Modifier.PROTECTED);
            addIdSetter(abstractBuilder, selfVar, true);
        }

        // Protected visibility so the private impl subclass can access these fields directly
        addPropertyFields(abstractBuilder, properties, Modifier.PROTECTED);
        abstractBuilder.addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PROTECTED).build());

        abstractBuilder.addMethod(MethodSpec.methodBuilder(SELF_METHOD)
            .addModifiers(Modifier.PROTECTED, Modifier.ABSTRACT)
            .returns(selfVar)
            .build());
        abstractBuilder.addMethod(MethodSpec.methodBuilder(BUILD_METHOD)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(entityVar)
            .build());

        addPropertySetters(abstractBuilder, selfVar, properties, true);

        final ParameterizedTypeName implSuperType = ParameterizedTypeName.get(abstractType, entityClassName, implType);

        final TypeSpec.Builder implBuilder = TypeSpec.classBuilder(implName)
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .superclass(implSuperType);

        implBuilder.addMethod(MethodSpec.methodBuilder(SELF_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PROTECTED)
            .returns(implType)
            .addStatement(RETURN_THIS)
            .build());

        implBuilder.addMethod(buildImplBuildMethod());

        return List.of(abstractBuilder.build(), implBuilder.build());
    }

    private MethodSpec buildImplBuildMethod() {

        final List<CodeBlock> args = new ArrayList<>();
        args.add(CodeBlock.of("id"));

        for (final PropertyDescriptor parentProp: parentProperties) {

            args.add(CodeBlock.of("$L", parentProp.fieldName()));
        }

        for (final PropertyDescriptor prop: properties) {

            args.add(CodeBlock.of("$L", prop.fieldName()));
        }

        return MethodSpec.methodBuilder(BUILD_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(entityClassName)
            .addStatement(RETURN_NEW_STMT, entityClassName, CodeBlock.join(args, ", "))
            .build();
    }

    private TypeName publicBuilderReturnType() {

        if (mode == Mode.FLAT) {

            return entityClassName.nestedClass(BUILDER_NAME);
        }
        final ClassName abstractType = entityClassName.nestedClass(abstractBuilderSimpleName());
        return ParameterizedTypeName.get(abstractType, WildcardTypeName.subtypeOf(Object.class),
            WildcardTypeName.subtypeOf(Object.class));
    }

    private ClassName implClassName() {

        if (mode == Mode.FLAT) {

            return entityClassName.nestedClass(BUILDER_NAME);
        }
        return entityClassName.nestedClass(entityClassName.simpleName() + BUILDER_IMPL_SUFFIX);
    }

    private List<PropertyDescriptor> allProperties() {

        if (parentProperties.isEmpty()) {

            return properties;
        }
        final List<PropertyDescriptor> all = new ArrayList<>(parentProperties);
        all.addAll(properties);
        return List.copyOf(all);
    }

    private void addIdField(final TypeSpec.Builder cls, final Modifier access) {

        cls.addField(FieldSpec.builder(idType, "id", access).addAnnotation(ProcessorClassNames.NULLABLE).build());
    }

    private static void addPropertyFields(
        final TypeSpec.Builder cls, final List<PropertyDescriptor> props, final Modifier access) {

        for (final PropertyDescriptor property: props) {

            final FieldSpec.Builder fieldBuilder = FieldSpec.builder(property.type(), property.fieldName(), access);

            if (property.isNullable()) {

                fieldBuilder.addAnnotation(ProcessorClassNames.NULLABLE);
            }
            cls.addField(fieldBuilder.build());
        }
    }

    private void addIdSetter(final TypeSpec.Builder cls, final TypeName returnType, final boolean useSelf) {

        cls.addMethod(buildSetter(returnType, "id", idType, true, useSelf));
    }

    private static void addPropertySetters(
        final TypeSpec.Builder cls, final TypeName returnType, final List<PropertyDescriptor> props,
        final boolean useSelf) {

        for (final PropertyDescriptor property: props) {

            cls.addMethod(
                buildSetter(returnType, property.fieldName(), property.type(), property.isNullable(), useSelf));
        }
    }

    private static MethodSpec buildSetter(
        final TypeName returnType, final String fieldName, final TypeName fieldType, final boolean nullable,
        final boolean useSelf) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(fieldName)
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(buildParameter(fieldType, fieldName, nullable));

        if (isCollectionType(fieldType)) {

            method.addStatement("this.$L = $L == null ? null : new $T($L)", fieldName, fieldName,
                defensiveCopyTypeName(fieldType), fieldName);
        } else {

            method.addStatement(ASSIGN_FIELD, fieldName, fieldName);
        }

        if (useSelf) {

            method.addStatement(RETURN_SELF);
        } else {

            method.addStatement(RETURN_THIS);
        }
        return method.build();
    }

    private static boolean isCollectionType(final TypeName type) {

        if (!(type instanceof final ParameterizedTypeName parameterized)) {

            return false;
        }
        final ClassName raw = parameterized.rawType;
        return raw.equals(SET_CLASS) || raw.equals(LIST_CLASS);
    }

    private static TypeName defensiveCopyTypeName(final TypeName type) {

        if (type instanceof final ParameterizedTypeName parameterized) {

            final ClassName rawCopy;

            if (parameterized.rawType.equals(LIST_CLASS)) {

                rawCopy = ARRAY_LIST;
            } else {

                rawCopy = LINKED_HASH_SET;
            }
            return ParameterizedTypeName.get(rawCopy, parameterized.typeArguments.toArray(new TypeName[0]));
        }
        throw new IllegalStateException("defensiveCopyTypeName called with non-parameterized type: " + type);
    }

    private MethodSpec buildBuildMethod(final List<PropertyDescriptor> props) {

        final List<CodeBlock> args = new ArrayList<>();
        args.add(CodeBlock.of("id"));

        for (final PropertyDescriptor property: props) {

            args.add(CodeBlock.of("$L", property.fieldName()));
        }

        return MethodSpec.methodBuilder(BUILD_METHOD)
            .addModifiers(Modifier.PUBLIC)
            .returns(entityClassName)
            .addStatement(RETURN_NEW_STMT, entityClassName, CodeBlock.join(args, ", "))
            .build();
    }

    private static ParameterSpec buildParameter(final TypeName type, final String name, final boolean nullable) {

        final ParameterSpec.Builder param = ParameterSpec.builder(type, name, Modifier.FINAL);

        if (nullable) {

            param.addAnnotation(ProcessorClassNames.NULLABLE);
        }
        return param.build();
    }

    private static String toGetterName(final PropertyDescriptor property) {

        return GetterNames.toGetterName(property.fieldName(), property.type());
    }

    /**
     * Builder generation mode.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Mode {

        /** Standalone — simple {@code Builder} class. */
        FLAT,

        /**
         * Inheritance root — abstract
         * {@code Builder&lt;C, B&gt;} + private impl.
         */
        PARENT,

        /**
         * Child entity — abstract builder extends
         * parent's builder.
         */
        CHILD
    }
}
