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
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ToStringMethodBuilder.MaskingDirective;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins {@link ToStringMethodBuilder}: the generated method routes
 * plain fields through {@code .field(...)}, {@code @Masked} fields
 * through {@code .maskedField(...)} with the resolved strategy,
 * collections through {@code .collectionField(...)}, and to-one
 * relationships through {@code .relationshipField(...)}; to-many
 * relationships are summarised by size.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ToStringMethodBuilderTest {

    /** Generated class simple name reused across cases. */
    private static final String CLASS_NAME = "EmployeeEntity";

    /** UUID type reused for id properties. */
    private static final TypeName UUID_TYPE = TypeName.get(UUID.class);

    /** String type reused for scalar properties. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** {@code @Masked} annotation type. */
    private static final ClassName MASKED = ProcessorClassNames.MASKED;

    /** {@code MaskStrategy} type for typed strategy members. */
    private static final ClassName MASK_STRATEGY = ProcessorClassNames.MASK_STRATEGY;

    /** {@code java.util} package literal reused by parameterized-type fixtures. */
    private static final String JAVA_UTIL = "java.util";

    /** Example package literal reused by relationship fixtures. */
    private static final String EXAMPLE_PACKAGE = "com.example";

    @Test
    void shouldEmitOverriddenStringToStringMethod() {

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of());

        assertThat(method.name).isEqualTo("toString");
        assertThat(method.returnType).isEqualTo(STRING_TYPE);
        assertThat(method.annotations).extracting(spec -> spec.type).contains(TypeName.get(Override.class));
    }

    @Test
    void shouldRenderIdFieldFirst() {

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of());

        assertThat(method.toString()).contains(".of(\"EmployeeEntity\")").contains(".field(\"id\", id)");
    }

    @Test
    void shouldRenderPlainScalarAsField() {

        final PropertyDescriptor name
            = new PropertyDescriptor("name", STRING_TYPE, List.of(), false, false, false, null);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(name));

        assertThat(method.toString()).contains(".field(\"name\", name)");
    }

    @Test
    void shouldRenderMaskedFieldWithDefaultStrategy() {

        final AnnotationSpec maskedSpec = AnnotationSpec.builder(MASKED).build();
        final PropertyDescriptor password
            = new PropertyDescriptor("password", STRING_TYPE, List.of(maskedSpec), false, false, false, null);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(password));

        assertThat(method.toString()).contains(".maskedField(\"password\", password, ").contains("MaskStrategy.FULL");
    }

    @Test
    void shouldRenderMaskedFieldWithExplicitStrategy() {

        final AnnotationSpec maskedSpec
            = AnnotationSpec.builder(MASKED).addMember("strategy", "$T.LAST_FOUR", MASK_STRATEGY).build();
        final PropertyDescriptor card
            = new PropertyDescriptor("card", STRING_TYPE, List.of(maskedSpec), false, false, false, null);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(card));

        assertThat(method.toString()).contains("MaskStrategy.LAST_FOUR");
    }

    @Test
    void shouldRenderCollectionFieldAsSizeSummary() {

        final TypeName listOfString = ParameterizedTypeName.get(ClassName.get(JAVA_UTIL, "List"), STRING_TYPE);
        final PropertyDescriptor roles
            = new PropertyDescriptor("roles", listOfString, List.of(), false, false, false, null);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(roles));

        assertThat(method.toString()).contains(".collectionField(\"roles\", roles)");
    }

    @Test
    void shouldRenderMapFieldAsSizeSummary() {

        final TypeName mapType = ParameterizedTypeName.get(ClassName.get(JAVA_UTIL, "Map"), STRING_TYPE, STRING_TYPE);
        final PropertyDescriptor attributes
            = new PropertyDescriptor("attributes", mapType, List.of(), false, false, false, null);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(attributes));

        assertThat(method.toString()).contains(".mapField(\"attributes\", attributes)");
    }

    @Test
    void shouldRenderToOneRelationshipByIdReference() {

        final ClassName target = ClassName.get(EXAMPLE_PACKAGE, "Company");
        final RelationshipDescriptor rel
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, target, target, "");
        final PropertyDescriptor company
            = new PropertyDescriptor("company", target, List.of(), false, false, false, rel);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(company));

        assertThat(method.toString()).contains(".relationshipField(\"company\", company, related -> related.getId())");
    }

    @Test
    void shouldRenderToManyRelationshipAsCollection() {

        final ClassName target = ClassName.get(EXAMPLE_PACKAGE, "Department");
        final RelationshipDescriptor rel
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.ONE_TO_MANY, target, target, "employee");
        final TypeName setType = ParameterizedTypeName.get(ClassName.get(JAVA_UTIL, "Set"), target);
        final PropertyDescriptor departments
            = new PropertyDescriptor("departments", setType, List.of(), false, false, false, rel);

        final MethodSpec method = ToStringMethodBuilder.build(CLASS_NAME, "id", UUID_TYPE, List.of(departments));

        assertThat(method.toString()).contains(".collectionField(\"departments\", departments)");
    }

    @Test
    void shouldResolveDefaultStrategyDirective() {

        final AnnotationSpec maskedSpec = AnnotationSpec.builder(MASKED).build();

        final MaskingDirective directive = ToStringMethodBuilder.resolveMasking(List.of(maskedSpec));

        assertThat(directive).isNotNull();
        assertThat(directive.strategyName()).isEqualTo("FULL");
        assertThat(directive.customFqn()).isNull();
    }

    @Test
    void shouldResolveCustomFunctionDirective() {

        final ClassName custom = ClassName.get("com.example.mask", "LicensePlateMask");
        final AnnotationSpec maskedSpec
            = AnnotationSpec.builder(MASKED).addMember("custom", "$T.class", custom).build();

        final MaskingDirective directive = ToStringMethodBuilder.resolveMasking(List.of(maskedSpec));

        assertThat(directive).isNotNull();
        assertThat(directive.customFqn()).isEqualTo("com.example.mask.LicensePlateMask");
        assertThat(directive.strategyName()).isNull();
    }

    @Test
    void shouldReturnNullDirectiveWhenNotMasked() {

        assertThat(ToStringMethodBuilder.resolveMasking(List.of())).isNull();
    }
}
