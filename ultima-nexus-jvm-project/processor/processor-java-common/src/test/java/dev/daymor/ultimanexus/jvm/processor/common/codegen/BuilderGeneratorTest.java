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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BuilderGenerator} generation of builder
 * pattern inner classes for entity code generation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BuilderGeneratorTest {

    /** Test package name. */
    private static final String PKG = "com.example";

    /** The java.util package. */
    private static final String JAVA_UTIL = "java.util";

    /** The entity class name used across tests. */
    private static final ClassName ENTITY_CLASS = ClassName.get(PKG, "CompanyEntity");

    /** The parent entity class name for inheritance tests. */
    private static final ClassName PARENT_CLASS = ClassName.get(PKG, "AnimalEntity");

    /** The child entity class name for inheritance tests. */
    private static final ClassName CHILD_CLASS = ClassName.get(PKG, "DogEntity");

    /** The UUID type used as ID type across tests. */
    private static final TypeName UUID_TYPE = TypeName.get(java.util.UUID.class);

    /** The String type used as property type across tests. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** The Nullable annotation class name. */
    private static final ClassName NULLABLE = ProcessorClassNames.NULLABLE;

    /** Common property field name. */
    private static final String NAME_FIELD = "name";

    /** Secondary property field name. */
    private static final String AGE_FIELD = "age";

    /** Parent property field name. */
    private static final String SPECIES_FIELD = "species";

    /** Child property field name. */
    private static final String BREED_FIELD = "breed";

    /** The builder class simple name. */
    private static final String BUILDER_NAME = "Builder";

    /** The parent concrete builder name. */
    private static final String ANIMAL_BUILDER_NAME = "AnimalEntityBuilder";

    /** Expected assignment statement for name. */
    private static final String THIS_NAME_ASSIGN = "this.name = name";

    /** Expected Nullable annotation string in generated code. */
    private static final String NULLABLE_ANNOTATION_STRING = "@org.jspecify.annotations.Nullable";

    /** Expected return-new pattern in generated code. */
    private static final String RETURN_NEW = "return new";

    /** Expected id builder call pattern in generated code. */
    private static final String ID_BUILDER_CALL = ".id(getId())";

    /** Number of methods for full flat builder (ctor + id + name + age + build). */
    private static final int ALL_METHODS_COUNT = 5;

    /** Number of fields for full builder (id + name + age). */
    private static final int ALL_FIELDS_COUNT = 3;

    /** Set type for collection tests. */
    private static final ClassName SET_TYPE = ClassName.get(JAVA_UTIL, "Set");

    /** Tag entity type for collection tests. */
    private static final ClassName TAG_ENTITY = ClassName.get(PKG, "TagEntity");

    private static PropertyDescriptor prop(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor nullableProp(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(AnnotationSpec.builder(NULLABLE).build()), false, false,
            false, null);
    }

    @Nested
    class FlatModeTests {

        @Test
        void shouldBuildAllArgsConstructorWithIdOnlyWhenNoProperties() {

            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, List.of());
            final MethodSpec ctor = gen.buildAllArgsConstructor();

            assertThat(ctor.isConstructor()).isTrue();
            assertThat(ctor.modifiers).containsExactly(Modifier.PRIVATE);
            assertThat(ctor.parameters).hasSize(1);
            assertThat(ctor.parameters.get(0).name).isEqualTo("id");
        }

        @Test
        void shouldBuildAllArgsCtorWithAllPropertiesWhenMultipleProvided() {

            final List<PropertyDescriptor> properties
                = List.of(prop(NAME_FIELD, STRING_TYPE), prop(AGE_FIELD, TypeName.INT));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final MethodSpec ctor = gen.buildAllArgsConstructor();

            assertThat(ctor.parameters).hasSize(ALL_FIELDS_COUNT);
            assertThat(ctor.parameters.get(1).name).isEqualTo(NAME_FIELD);
            assertThat(ctor.parameters.get(2).name).isEqualTo(AGE_FIELD);
            final String code = ctor.toString();
            assertThat(code).contains(THIS_NAME_ASSIGN).contains("this.age = age");
        }

        @Test
        void shouldAddNullableAnnotationToParamWhenPropertyIsNullable() {

            final List<PropertyDescriptor> properties = List.of(nullableProp(NAME_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final MethodSpec ctor = gen.buildAllArgsConstructor();

            assertThat(ctor.toString()).contains(NULLABLE_ANNOTATION_STRING);
        }

        @Test
        void shouldBuildStaticBuilderMethodReturningBuilder() {

            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, List.of());
            final MethodSpec method = gen.buildBuilderMethod();

            assertThat(method.name).isEqualTo("builder");
            assertThat(method.modifiers).contains(Modifier.PUBLIC, Modifier.STATIC);
            assertThat(method.returnType.toString()).isEqualTo("com.example.CompanyEntity.Builder");
            assertThat(method.toString()).contains(RETURN_NEW);
        }

        @Test
        void shouldBuildToBuilderWithIdAndAllProperties() {

            final List<PropertyDescriptor> properties = List.of(prop(NAME_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final MethodSpec method = gen.buildToBuilderMethod();

            assertThat(method.name).isEqualTo("toBuilder");
            final String code = method.toString();
            assertThat(code).contains(ID_BUILDER_CALL).contains(".name(this.name)");
        }

        @Test
        void shouldBuildFlatBuilderTypeWithFieldsAndSetters() {

            final List<PropertyDescriptor> properties
                = List.of(prop(NAME_FIELD, STRING_TYPE), prop(AGE_FIELD, TypeName.INT));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            assertThat(types).hasSize(1);
            final TypeSpec builderType = types.get(0);
            assertThat(builderType.name).isEqualTo(BUILDER_NAME);
            assertThat(builderType.modifiers).contains(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL);
            assertThat(builderType.fieldSpecs).hasSize(ALL_FIELDS_COUNT);
            assertThat(builderType.methodSpecs).hasSize(ALL_METHODS_COUNT);
        }

        @Test
        void shouldBuildBuildMethodCallingConstructor() {

            final List<PropertyDescriptor> properties = List.of(prop(NAME_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            assertThat(types.get(0).toString()).contains(RETURN_NEW).contains("id, name");
        }

        @Test
        void shouldReturnBuilderAsConcreteBuilderSimpleName() {

            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, List.of());
            assertThat(gen.abstractBuilderSimpleName()).isEqualTo(BUILDER_NAME);
        }
    }

    @Nested
    class ParentModeTests {

        @Test
        void shouldBuildAbstractBuilderWithSelfTypeParameter() {

            final List<PropertyDescriptor> properties = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.parent(PARENT_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            assertThat(types).hasSize(2);
            final TypeSpec abstractBuilder = types.get(0);
            assertThat(abstractBuilder.name).isEqualTo(ANIMAL_BUILDER_NAME);
            assertThat(abstractBuilder.modifiers).contains(Modifier.PUBLIC, Modifier.STATIC, Modifier.ABSTRACT);
            assertThat(abstractBuilder.typeVariables).hasSize(2);
            assertThat(abstractBuilder.typeVariables.get(0).name).isEqualTo("C");
            assertThat(abstractBuilder.typeVariables.get(1).name).isEqualTo("B");
        }

        @Test
        void shouldReturnPrivateImplAsSiblingType() {

            final BuilderGenerator gen
                = BuilderGenerator.parent(PARENT_CLASS, UUID_TYPE, List.of(prop(SPECIES_FIELD, STRING_TYPE)));
            final List<TypeSpec> types = gen.buildBuilderTypes();

            assertThat(types).hasSize(2);
            final TypeSpec implBuilder = types.get(1);
            assertThat(implBuilder.name).isEqualTo("AnimalEntityBuilderImpl");
            assertThat(implBuilder.modifiers).contains(Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL);
        }

        @Test
        void shouldHaveAbstractSelfAndBuildMethods() {

            final BuilderGenerator gen = BuilderGenerator.parent(PARENT_CLASS, UUID_TYPE, List.of());
            final List<TypeSpec> types = gen.buildBuilderTypes();
            final String code = types.get(0).toString();

            assertThat(code).contains("protected abstract B self()");
            assertThat(code).contains("public abstract C build()");
        }

        @Test
        void shouldBuildStaticFactoryReturningWildcardBuilder() {

            final BuilderGenerator gen = BuilderGenerator.parent(PARENT_CLASS, UUID_TYPE, List.of());
            final MethodSpec method = gen.buildBuilderMethod();

            assertThat(method.returnType.toString()).isEqualTo("com.example.AnimalEntity.AnimalEntityBuilder<?, ?>");
        }

        @Test
        void shouldReturnEntityBuilderAsConcreteBuilderSimpleName() {

            final BuilderGenerator gen = BuilderGenerator.parent(PARENT_CLASS, UUID_TYPE, List.of());
            assertThat(gen.abstractBuilderSimpleName()).isEqualTo(ANIMAL_BUILDER_NAME);
        }
    }

    @Nested
    class ChildModeTests {

        @Test
        void shouldBuildChildAbstractBuilderExtendingParent() {

            final List<PropertyDescriptor> parentProps = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final List<PropertyDescriptor> childProps = List.of(prop(BREED_FIELD, STRING_TYPE));
            final BuilderGenerator gen
                = BuilderGenerator.child(CHILD_CLASS, UUID_TYPE, childProps, PARENT_CLASS, parentProps);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            assertThat(types).hasSize(2);
            final TypeSpec abstractBuilder = types.get(0);
            assertThat(abstractBuilder.name).isEqualTo("DogEntityBuilder");
            assertThat(abstractBuilder.modifiers).contains(Modifier.PUBLIC, Modifier.STATIC, Modifier.ABSTRACT);
            assertThat(abstractBuilder.superclass.toString()).contains("AnimalEntity.AnimalEntityBuilder");
        }

        @Test
        void shouldBuildChildToBuilderReadingParentViaGetters() {

            final List<PropertyDescriptor> parentProps = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final List<PropertyDescriptor> childProps = List.of(prop(BREED_FIELD, STRING_TYPE));
            final BuilderGenerator gen
                = BuilderGenerator.child(CHILD_CLASS, UUID_TYPE, childProps, PARENT_CLASS, parentProps);
            final MethodSpec method = gen.buildToBuilderMethod();

            final String code = method.toString();
            assertThat(code).contains(ID_BUILDER_CALL);
            assertThat(code).contains(".species(getSpecies())");
            assertThat(code).contains(".breed(this.breed)");
        }

        @Test
        void shouldBuildChildAllArgsCtorWithSuperCall() {

            final List<PropertyDescriptor> parentProps = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final List<PropertyDescriptor> childProps = List.of(prop(BREED_FIELD, STRING_TYPE));
            final BuilderGenerator gen
                = BuilderGenerator.child(CHILD_CLASS, UUID_TYPE, childProps, PARENT_CLASS, parentProps);
            final MethodSpec ctor = gen.buildChildAllArgsConstructor();

            final String code = ctor.toString();
            assertThat(code).contains("super(id, species)");
            assertThat(code).contains("this.breed = breed");
        }

        @Test
        void shouldBuildImplBuildMethodWithAllArguments() {

            final List<PropertyDescriptor> parentProps = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final List<PropertyDescriptor> childProps = List.of(prop(BREED_FIELD, STRING_TYPE));
            final BuilderGenerator gen
                = BuilderGenerator.child(CHILD_CLASS, UUID_TYPE, childProps, PARENT_CLASS, parentProps);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            final String implCode = types.get(1).toString();
            assertThat(implCode).contains("return new com.example.DogEntity(id, species, breed)");
        }

        @Test
        void shouldOnlyGenerateChildSpecificSettersOnAbstractBuilder() {

            final List<PropertyDescriptor> parentProps = List.of(prop(SPECIES_FIELD, STRING_TYPE));
            final List<PropertyDescriptor> childProps = List.of(prop(BREED_FIELD, STRING_TYPE));
            final BuilderGenerator gen
                = BuilderGenerator.child(CHILD_CLASS, UUID_TYPE, childProps, PARENT_CLASS, parentProps);
            final List<TypeSpec> types = gen.buildBuilderTypes();
            final TypeSpec abstractBuilder = types.get(0);

            final List<String> methodNames = abstractBuilder.methodSpecs.stream().map(m -> m.name).toList();
            assertThat(methodNames).contains(BREED_FIELD, "self", "build");
            assertThat(methodNames).doesNotContain(SPECIES_FIELD, "id");
        }
    }

    @Nested
    class CollectionDefensiveCopyTests {

        @Test
        void shouldDefensivelyCopySetInSetter() {

            final TypeName setType = ParameterizedTypeName.get(SET_TYPE, TAG_ENTITY);
            final List<PropertyDescriptor> properties = List.of(nullableProp("tags", setType));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            final String code = types.get(0).toString();
            assertThat(code).contains("new java.util.LinkedHashSet<com.example.TagEntity>(tags)");
        }

        @Test
        void shouldDefensivelyCopyListInSetter() {

            final TypeName listType = ParameterizedTypeName.get(ClassName.get(JAVA_UTIL, "List"), TAG_ENTITY);
            final List<PropertyDescriptor> properties = List.of(nullableProp("items", listType));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            final String code = types.get(0).toString();
            assertThat(code).contains("new java.util.ArrayList<com.example.TagEntity>(items)");
        }

        @Test
        void shouldNotDefensivelyCopyScalarInSetter() {

            final List<PropertyDescriptor> properties = List.of(prop(NAME_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            final String code = types.get(0).toString();
            assertThat(code).contains(THIS_NAME_ASSIGN);
            assertThat(code).doesNotContain("LinkedHashSet").doesNotContain("ArrayList");
        }
    }

    @Nested
    class NullableAnnotationTests {

        @Test
        void shouldAddNullableToBuilderFieldWhenPropertyIsNullable() {

            final List<PropertyDescriptor> properties = List.of(nullableProp(NAME_FIELD, STRING_TYPE));
            final BuilderGenerator gen = BuilderGenerator.flat(ENTITY_CLASS, UUID_TYPE, properties);
            final List<TypeSpec> types = gen.buildBuilderTypes();

            final String nameFieldCode = types.get(0).fieldSpecs.get(1).toString();
            assertThat(nameFieldCode).contains(NULLABLE_ANNOTATION_STRING);
        }
    }
}
