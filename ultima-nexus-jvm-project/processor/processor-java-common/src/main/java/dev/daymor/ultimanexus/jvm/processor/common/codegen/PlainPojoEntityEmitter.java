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
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.element.GetterNames;

/**
 * Emits the vendor-neutral plain-POJO scaffolding shared by every
 * store-free entity generator — the all-args constructor, the
 * {@code builder()} / {@code toBuilder()} factories, the id and scalar
 * getters, and the nested immutable {@code Builder} type.
 *
 * <p>
 * A store-free entity (jOOQ's generated-table backend, Spring Data
 * R2DBC's reactive mapping) is a plain POJO whose construction shape is
 * identical regardless of the persistence backend — only the
 * class-level and field-level mapping annotations differ, and those
 * stay in the backend-specific generator. This emitter centralises the
 * shape so each generator is left with just its annotations and field
 * declarations. It carries no persistence import, so it lives in the
 * vendor-neutral common module and the layering guard stays green.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec ctor = PlainPojoEntityEmitter.allArgsConstructor(idType, scalars);
 *
 * TypeSpec builder = PlainPojoEntityEmitter.builderType(entityType, idType, scalars);
 * }
 *
 * @author Malcolm Rozé
 * @see    PropertyDescriptor
 * @since  0.9.0
 */
public final class PlainPojoEntityEmitter {

    /** The id field name. */
    public static final String ID_FIELD = "id";

    /**
     * How far the generated all-args constructor is opened up.
     */
    public enum ConstructorAccess {

        /** Private — the entity is built only through its builder. */
        CLOSED,

        /**
         * Package-private — a generated peer in the same package, such as
         * a compile-time serializer's converter, constructs the entity
         * directly.
         */
        SAME_PACKAGE
    }

    /** The nested builder type's simple name. */
    private static final String BUILDER = "Builder";

    /** Field-assignment statement template. */
    private static final String ASSIGN = "this.$N = $N";

    /** Field-return statement template. */
    private static final String RETURN_FIELD = "return $N";

    private PlainPojoEntityEmitter() {

        // Not instantiable
    }

    /**
     * Returns the nested {@code Builder} class name for the entity.
     *
     * @param  entityType the entity class name.
     * @return            the nested builder class name.
     */
    public static ClassName builderClass(final ClassName entityType) {

        return entityType.nestedClass(BUILDER);
    }

    /**
     * Builds a private {@code @Nullable} field declaration.
     *
     * @param  type the field type.
     * @param  name the field name.
     * @return      the field spec.
     */
    public static FieldSpec nullableField(final TypeName type, final String name) {

        return FieldSpec.builder(type, name, Modifier.PRIVATE).addAnnotation(ProcessorClassNames.NULLABLE).build();
    }

    /**
     * Builds a private {@code @Nullable} field for a property, carrying its
     * Bean Validation annotations.
     *
     * <p>
     * An entity that also serves as the request body is validated through
     * its fields, so a constraint the property declares must reach the
     * generated field or the request is never checked against it.
     * </p>
     *
     * {@snippet :
     *
     * builder.addField(PlainPojoEntityEmitter.scalarField(property));
     * }
     *
     * @param  property the property the field stores.
     * @return          the field spec.
     */
    public static FieldSpec scalarField(final PropertyDescriptor property) {

        return FieldSpec.builder(property.type(), property.fieldName(), Modifier.PRIVATE)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addAnnotations(AnnotationSpecs.beanValidation(property.annotations()))
            .build();
    }

    /**
     * Builds the private all-args constructor assigning the id and
     * every scalar field.
     *
     * @param  idType  the boxed id type.
     * @param  scalars the scalar properties.
     * @return         the constructor spec.
     */
    public static MethodSpec allArgsConstructor(final TypeName idType, final List<PropertyDescriptor> scalars) {

        return allArgsConstructor(idType, scalars, ConstructorAccess.CLOSED);
    }

    /**
     * Builds the all-args constructor assigning the id and every
     * scalar field, at the given visibility.
     *
     * <p>
     * A serializer that binds converters at compile time reads the
     * generated class from the same package and needs a constructor it
     * can call; a private one leaves it with no way to build the
     * instance. Opening up is opt-in so the entity stays closed on every
     * stack that does not put it on the wire.
     * </p>
     *
     * @param  idType  the boxed id type.
     * @param  scalars the scalar properties.
     * @param  access  how far the constructor is opened up.
     * @return         the constructor spec.
     */
    public static MethodSpec allArgsConstructor(
        final TypeName idType, final List<PropertyDescriptor> scalars, final ConstructorAccess access) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder();

        if (access == ConstructorAccess.CLOSED) {

            constructor.addModifiers(Modifier.PRIVATE);
        }
        constructor.addParameter(nullableParameter(idType, ID_FIELD));
        constructor.addStatement(ASSIGN, ID_FIELD, ID_FIELD);

        for (final PropertyDescriptor property: scalars) {

            constructor.addParameter(nullableParameter(property.type(), property.fieldName()));
            constructor.addStatement(ASSIGN, property.fieldName(), property.fieldName());
        }
        return constructor.build();
    }

    /**
     * Builds the static {@code builder()} factory.
     *
     * @param  entityType the entity class name.
     * @return            the factory method spec.
     */
    public static MethodSpec builderMethod(final ClassName entityType) {

        return MethodSpec.methodBuilder("builder")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(builderClass(entityType))
            .addStatement("return new $T()", builderClass(entityType))
            .build();
    }

    /**
     * Builds the {@code toBuilder()} method seeding a builder from the
     * current instance's fields.
     *
     * @param  entityType the entity class name.
     * @param  scalars    the scalar properties.
     * @return            the method spec.
     */
    public static MethodSpec toBuilderMethod(final ClassName entityType, final List<PropertyDescriptor> scalars) {

        final MethodSpec.Builder method
            = MethodSpec.methodBuilder("toBuilder").addModifiers(Modifier.PUBLIC).returns(builderClass(entityType));
        final List<String> setters = new ArrayList<>();
        setters.add(setterCall(ID_FIELD));

        for (final PropertyDescriptor property: scalars) {

            setters.add(setterCall(property.fieldName()));
        }
        method.addStatement("return new $T().$L", builderClass(entityType), String.join(".", setters));
        return method.build();
    }

    /**
     * Builds the overriding {@code getId()} accessor.
     *
     * @param  idType the boxed id type.
     * @return        the getter spec.
     */
    public static MethodSpec idGetter(final TypeName idType) {

        return MethodSpec.methodBuilder("getId")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(idType)
            .addStatement(RETURN_FIELD, ID_FIELD)
            .build();
    }

    /**
     * Builds the getter for a scalar property.
     *
     * @param  property the scalar property.
     * @return          the getter spec.
     */
    public static MethodSpec scalarGetter(final PropertyDescriptor property) {

        return MethodSpec.methodBuilder(GetterNames.toGetterName(property.fieldName(), property.type()))
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(property.type())
            .addStatement(RETURN_FIELD, property.fieldName())
            .build();
    }

    /**
     * Builds the nested immutable {@code Builder} type with a setter
     * per field and a {@code build()} method.
     *
     * @param  entityType the entity class name.
     * @param  idType     the boxed id type.
     * @param  scalars    the scalar properties.
     * @return            the builder type spec.
     */
    public static TypeSpec builderType(
        final ClassName entityType, final TypeName idType, final List<PropertyDescriptor> scalars) {

        final ClassName builderClass = builderClass(entityType);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(BUILDER)
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
            .addField(nullableField(idType, ID_FIELD))
            .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
            .addMethod(builderSetter(builderClass, idType, ID_FIELD));

        for (final PropertyDescriptor property: scalars) {

            builder.addField(nullableField(property.type(), property.fieldName()));
            builder.addMethod(builderSetter(builderClass, property.type(), property.fieldName()));
        }
        builder.addMethod(buildMethod(entityType, scalars));
        return builder.build();
    }

    private static String setterCall(final String field) {

        return field + "(this." + field + ')';
    }

    private static MethodSpec builderSetter(final ClassName builderClass, final TypeName type, final String name) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(builderClass)
            .addParameter(nullableParameter(type, name))
            .addStatement(ASSIGN, name, name)
            .addStatement("return this")
            .build();
    }

    private static MethodSpec buildMethod(final ClassName entityType, final List<PropertyDescriptor> scalars) {

        final List<String> args = new ArrayList<>();
        args.add(ID_FIELD);

        for (final PropertyDescriptor property: scalars) {

            args.add(property.fieldName());
        }
        return MethodSpec.methodBuilder("build")
            .addModifiers(Modifier.PUBLIC)
            .returns(entityType)
            .addStatement("return new $T($L)", entityType, String.join(", ", args))
            .build();
    }

    private static ParameterSpec nullableParameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name, Modifier.FINAL).addAnnotation(ProcessorClassNames.NULLABLE).build();
    }
}
