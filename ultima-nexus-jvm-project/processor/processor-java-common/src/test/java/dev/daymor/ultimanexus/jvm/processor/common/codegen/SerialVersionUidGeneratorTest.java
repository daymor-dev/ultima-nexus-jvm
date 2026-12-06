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

import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SerialVersionUidGenerator} deterministic
 * generation of serialVersionUID values based on class metadata.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SerialVersionUidGeneratorTest {

    /** The fully qualified class name used across tests. */
    private static final String CLASS_NAME = "com.example.CompanyEntity";

    /** The UUID type used as ID type across tests. */
    private static final TypeName UUID_TYPE = TypeName.get(java.util.UUID.class);

    /** The String type used as property type across tests. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** Common property field name used in most tests. */
    private static final String NAME_PROPERTY = "name";

    /** Common property field name used in type-differs test. */
    private static final String VALUE_PROPERTY = "value";

    @Test
    void shouldProduceDeterministicUidWhenSameInputProvided() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(NAME_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, properties);
        final long uid2 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, properties);

        // Assert
        assertThat(uid1).isEqualTo(uid2);
    }

    @Test
    void shouldProduceDifferentUidWhenClassNameDiffers() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(NAME_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, properties);
        final long uid2 = SerialVersionUidGenerator.compute("com.example.OtherEntity", UUID_TYPE, properties);

        // Assert
        assertThat(uid1).isNotEqualTo(uid2);
    }

    @Test
    void shouldProduceDifferentUidWhenIdTypeDiffers() {

        // Arrange
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(NAME_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, properties);
        final long uid2 = SerialVersionUidGenerator.compute(CLASS_NAME, TypeName.LONG, properties);

        // Assert
        assertThat(uid1).isNotEqualTo(uid2);
    }

    @Test
    void shouldProduceDifferentUidWhenPropertyOrderDiffers() {

        // Arrange
        final PropertyDescriptor name
            = new PropertyDescriptor(NAME_PROPERTY, STRING_TYPE, List.of(), false, false, false, null);
        final PropertyDescriptor age
            = new PropertyDescriptor("age", TypeName.INT, List.of(), false, false, false, null);

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, List.of(name, age));
        final long uid2 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, List.of(age, name));

        // Assert
        assertThat(uid1).isNotEqualTo(uid2);
    }

    @Test
    void shouldProduceValidUidWhenPropertiesAreEmpty() {

        // Arrange
        final List<PropertyDescriptor> properties = List.of();

        // Act
        final long uid = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, properties);

        // Assert
        assertThat(uid).isNotZero();
    }

    @Test
    void shouldProduceDifferentUidWhenPropertyNameDiffers() {

        // Arrange
        final List<PropertyDescriptor> props1
            = List.of(new PropertyDescriptor(NAME_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));
        final List<PropertyDescriptor> props2
            = List.of(new PropertyDescriptor("title", STRING_TYPE, List.of(), false, false, false, null));

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, props1);
        final long uid2 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, props2);

        // Assert
        assertThat(uid1).isNotEqualTo(uid2);
    }

    @Test
    void shouldProduceDifferentUidWhenPropertyTypeDiffers() {

        // Arrange
        final List<PropertyDescriptor> props1
            = List.of(new PropertyDescriptor(VALUE_PROPERTY, STRING_TYPE, List.of(), false, false, false, null));
        final List<PropertyDescriptor> props2
            = List.of(new PropertyDescriptor(VALUE_PROPERTY, TypeName.INT, List.of(), false, false, false, null));

        // Act
        final long uid1 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, props1);
        final long uid2 = SerialVersionUidGenerator.compute(CLASS_NAME, UUID_TYPE, props2);

        // Assert
        assertThat(uid1).isNotEqualTo(uid2);
    }
}
