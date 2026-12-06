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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral {@code @ValueObject} resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceValueObjectResolverTest {

    /** The {@code @ValueObject} annotation FQN. */
    private static final String VALUE_OBJECT_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObject";

    /** The {@code @ValueObjects} container annotation FQN. */
    private static final String VALUE_OBJECTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.ValueObjects";

    /** The qualified name of the type under resolution. */
    private static final String EMPLOYEE_FQN = "com.example.Employee";

    /** The package generated value objects land in. */
    private static final String TARGET_PACKAGE = "com.example";

    /** The group name the probes assign fields to. */
    private static final String CONTACT_GROUP = "ContactInfo";

    /** The annotation member naming the group. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member overriding the generated class name. */
    private static final String CLASS_NAME_MEMBER = "className";

    /** The email field name. */
    private static final String EMAIL_FIELD = "email";

    /** The phone field name. */
    private static final String PHONE_FIELD = "phone";

    /** The ungrouped field name. */
    private static final String FIRST_NAME_FIELD = "firstName";

    /** The decapitalised embedded field name for the contact group. */
    private static final String CONTACT_FIELD = "contactInfo";

    /** The class-name override the type-level probes write. */
    private static final String REACHABILITY = "Reachability";

    /** A second group name, proving the container carries every entry. */
    private static final String TELEPHONY = "Telephony";

    /** The declared type of every probe component. */
    private static final String STRING_TYPE = "java.lang.String";

    private static PropertyDescriptor property(final String fieldName) {

        return new PropertyDescriptor(fieldName, TypeName.get(String.class), List.of(), false, false, false, null);
    }

    private static List<PropertyDescriptor> properties() {

        return List.of(property(FIRST_NAME_FIELD), property(EMAIL_FIELD), property(PHONE_FIELD));
    }

    private static FakeSourceProperty grouped(final String fieldName, final String group) {

        return FakeSourceProperty.of(fieldName, STRING_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN).with(VALUE_MEMBER, group));
    }

    private static FakeSourceType employee(final FakeSourceProperty... components) {

        return FakeSourceType.withProperties(EMPLOYEE_FQN, SourceShape.RECORD, List.of(components), List.of());
    }

    @Test
    @DisplayName("Should return no result when no field names a group")
    void shouldReturnNoResultWhenNoFieldNamesGroup() {

        // Arrange
        final FakeSourceType type = employee(FakeSourceProperty.of(FIRST_NAME_FIELD, STRING_TYPE));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("Should replace the grouped fields with a single embedded property")
    void shouldReplaceGroupedFieldsWithEmbeddedProperty() {

        // Arrange
        final FakeSourceType type = employee(FakeSourceProperty.of(FIRST_NAME_FIELD, STRING_TYPE),
            grouped(EMAIL_FIELD, CONTACT_GROUP), grouped(PHONE_FIELD, CONTACT_GROUP));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.rewrittenProperties()).extracting(PropertyDescriptor::fieldName)
            .containsExactly(FIRST_NAME_FIELD, CONTACT_FIELD);
        assertThat(result.embeddableTypes()).hasSize(1);
        assertThat(result.embeddableTypes().getFirst().generatedClassName())
            .isEqualTo(ClassName.get(TARGET_PACKAGE, CONTACT_GROUP));
    }

    @Test
    @DisplayName("Should carry the grouped fields into the embeddable type in order")
    void shouldCarryGroupedFieldsIntoEmbeddableType() {

        // Arrange
        final FakeSourceType type = employee(FakeSourceProperty.of(FIRST_NAME_FIELD, STRING_TYPE),
            grouped(EMAIL_FIELD, CONTACT_GROUP), grouped(PHONE_FIELD, CONTACT_GROUP));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.embeddableTypes().getFirst().properties()).extracting(PropertyDescriptor::fieldName)
            .containsExactly(EMAIL_FIELD, PHONE_FIELD);
        assertThat(result.embeddableTypes().getFirst().sourceFieldNames()).containsExactly(EMAIL_FIELD, PHONE_FIELD);
    }

    @Test
    @DisplayName("Should capitalise a lower-case group name for the generated class")
    void shouldCapitaliseLowerCaseGroupName() {

        // Arrange
        final FakeSourceType type = employee(grouped(EMAIL_FIELD, "contact"));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.embeddableTypes().getFirst().generatedClassName())
            .isEqualTo(ClassName.get(TARGET_PACKAGE, "Contact"));
    }

    @Test
    @DisplayName("Should read a field-level group named by the class-name member")
    void shouldReadFieldLevelGroupNamedByClassNameMember() {

        // Arrange
        final FakeSourceType type = employee(FakeSourceProperty.of(EMAIL_FIELD, STRING_TYPE)
            .withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN).with(CLASS_NAME_MEMBER, CONTACT_GROUP)));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.embeddableTypes().getFirst().generatedClassName())
            .isEqualTo(ClassName.get(TARGET_PACKAGE, CONTACT_GROUP));
    }

    @Test
    @DisplayName("Should ignore a field-level annotation that names no group at all")
    void shouldIgnoreFieldLevelAnnotationWithoutGroupName() {

        // Arrange
        final FakeSourceType type = employee(
            FakeSourceProperty.of(EMAIL_FIELD, STRING_TYPE).withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN)));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("Should apply the type-level class-name override when the field names the same group")
    void shouldApplyTypeLevelClassNameOverride() {

        // Arrange
        final FakeSourceType type = employee(grouped(EMAIL_FIELD, REACHABILITY))
            .withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN).with(CLASS_NAME_MEMBER, REACHABILITY));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.embeddableTypes().getFirst().generatedClassName())
            .isEqualTo(ClassName.get(TARGET_PACKAGE, REACHABILITY));
        assertThat(result.rewrittenProperties()).extracting(PropertyDescriptor::fieldName).contains("reachability");
    }

    @Test
    @DisplayName("Should key a type-level config by its class name, leaving a differently named group unconfigured")
    void shouldKeyTypeLevelConfigByClassName() {

        // Arrange
        final FakeSourceType type
            = employee(grouped(EMAIL_FIELD, CONTACT_GROUP)).withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN)
                .with(VALUE_MEMBER, CONTACT_GROUP)
                .with(CLASS_NAME_MEMBER, REACHABILITY));

        // Assert
        assertThat(SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE)
            .embeddableTypes()
            .getFirst()
            .generatedClassName()).isEqualTo(ClassName.get(TARGET_PACKAGE, CONTACT_GROUP));
    }

    @Test
    @DisplayName("Should copy the declared field annotations onto the embedded property")
    void shouldCopyDeclaredFieldAnnotationsOntoEmbeddedProperty() {

        // Arrange
        final FakeSourceType type
            = employee(grouped(EMAIL_FIELD, CONTACT_GROUP)).withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECT_FQN)
                .with(VALUE_MEMBER, CONTACT_GROUP)
                .with("fieldAnnotations", List.of("org.jspecify.annotations.Nullable")));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.rewrittenProperties()).filteredOn(descriptor -> CONTACT_FIELD.equals(descriptor.fieldName()))
            .singleElement()
            .satisfies(descriptor -> assertThat(descriptor.annotations()).hasSize(1));
    }

    @Test
    @DisplayName("Should read every group declared through the repeatable container")
    void shouldReadEveryGroupFromRepeatableContainer() {

        // Arrange
        final FakeSourceType type = employee(grouped(EMAIL_FIELD, REACHABILITY), grouped(PHONE_FIELD, TELEPHONY))
            .withAnnotation(FakeSourceAnnotation.of(VALUE_OBJECTS_FQN)
                .with(VALUE_MEMBER,
                    List.of(FakeSourceAnnotation.of(VALUE_OBJECT_FQN).with(CLASS_NAME_MEMBER, REACHABILITY),
                        FakeSourceAnnotation.of(VALUE_OBJECT_FQN).with(VALUE_MEMBER, TELEPHONY))));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result.embeddableTypes()).extracting(info -> info.generatedClassName().simpleName())
            .containsExactly(REACHABILITY, TELEPHONY);
    }

    @Test
    @DisplayName("Should skip a grouped component that has no matching property descriptor")
    void shouldSkipGroupedComponentWithoutMatchingDescriptor() {

        // Arrange
        final FakeSourceType type = employee(grouped("unlisted", CONTACT_GROUP));

        // Act
        final ValueObjectResult result = SourceValueObjectResolver.resolve(type, properties(), TARGET_PACKAGE);

        // Assert
        assertThat(result).isNull();
    }
}
