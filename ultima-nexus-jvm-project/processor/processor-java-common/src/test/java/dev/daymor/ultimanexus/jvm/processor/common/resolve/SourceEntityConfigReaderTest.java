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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral nested {@code @EntityConfig} reader.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceEntityConfigReaderTest {

    /** The generator annotation carrying the nested configuration. */
    private static final String STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The nested configuration annotation. */
    private static final String ENTITY_CONFIG_FQN = "dev.daymor.ultimanexus.jvm.annotation.EntityConfig";

    /** The nested inheritance annotation. */
    private static final String INHERITANCE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Inheritance";

    /** The attribute normally holding the nested configuration. */
    private static final String ENTITY_ATTR = "entity";

    /** The qualified name of the type used by the probes. */
    private static final String VOUCHER_FQN = "com.example.Voucher";

    /** The table name the naming probes write. */
    private static final String TABLE_NAME = "voucher";

    /** The attribute naming the generated table. */
    private static final String TABLE_NAME_ATTR = "tableName";

    /** The attribute aliasing the nested configuration. */
    private static final String VALUE_ATTR = "value";

    /** The attribute holding the nested inheritance configuration. */
    private static final String INHERITANCE_ATTR = "inheritance";

    /** The attribute naming the parent type. */
    private static final String PARENT_ATTR = "parent";

    /** The package the naming probe writes. */
    private static final String TARGET_PACKAGE = "com.example.persistence";

    /** The inheritance strategy the probe writes. */
    private static final String JOINED = "JOINED";

    /** The discriminator column the probe writes. */
    private static final String DISCRIMINATOR_COLUMN = "kind";

    /** The discriminator value the probe writes. */
    private static final String DISCRIMINATOR_VALUE = "VOUCHER";

    /** The parent type the inheritance probe writes. */
    private static final String PARENT_FQN = "com.example.BaseVoucher";

    /** The entity suffix the naming probe writes. */
    private static final String ENTITY_SUFFIX = "Jpa";

    private static FakeSourceType voucher() {

        return FakeSourceType.of(VOUCHER_FQN, SourceShape.RECORD, List.of("id"), List.of());
    }

    private static FakeSourceAnnotation entityConfig() {

        return FakeSourceAnnotation.of(ENTITY_CONFIG_FQN);
    }

    @Test
    @DisplayName("Should return the defaults when the generator annotation is absent")
    void shouldReturnDefaultsWhenAnnotationAbsent() {

        // Arrange
        final FakeSourceType type = voucher();

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.tableName()).isEmpty();
        assertThat(result.versioned()).isFalse();
    }

    @Test
    @DisplayName("Should return the defaults when the nested configuration is absent")
    void shouldReturnDefaultsWhenNestedConfigAbsent() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.entitySuffix()).isEmpty();
    }

    @Test
    @DisplayName("Should read the naming values and the persistence flags")
    void shouldReadNamingValuesAndFlags() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
            .with(ENTITY_ATTR,
                entityConfig().with(TABLE_NAME_ATTR, TABLE_NAME)
                    .with("entitySuffix", ENTITY_SUFFIX)
                    .with("packageName", TARGET_PACKAGE)
                    .with("versioned", true)
                    .with("auditable", true)
                    .with("softDelete", true)));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.tableName()).isEqualTo(TABLE_NAME);
        assertThat(result.entitySuffix()).isEqualTo(ENTITY_SUFFIX);
        assertThat(result.packageName()).isEqualTo(TARGET_PACKAGE);
        assertThat(result.versioned()).isTrue();
        assertThat(result.auditable()).isTrue();
        assertThat(result.softDelete()).isTrue();
    }

    @Test
    @DisplayName("Should fall back to the value alias when the named attribute is unset")
    void shouldFallBackToValueAliasWhenNamedAttributeUnset() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(
            FakeSourceAnnotation.of(STACK_FQN).with(VALUE_ATTR, entityConfig().with(TABLE_NAME_ATTR, TABLE_NAME)));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.tableName()).isEqualTo(TABLE_NAME);
    }

    @Test
    @DisplayName("Should prefer the named attribute over the value alias")
    void shouldPreferNamedAttributeOverValueAlias() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
            .with(ENTITY_ATTR, entityConfig().with(TABLE_NAME_ATTR, TABLE_NAME))
            .with(VALUE_ATTR, entityConfig().with(TABLE_NAME_ATTR, "ignored")));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.tableName()).isEqualTo(TABLE_NAME);
    }

    @Test
    @DisplayName("Should read the nested inheritance strategy as a bare constant name")
    void shouldReadNestedInheritanceStrategy() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
            .with(ENTITY_ATTR,
                entityConfig().with(INHERITANCE_ATTR,
                    FakeSourceAnnotation.of(INHERITANCE_FQN)
                        .with("strategy", JOINED)
                        .with("discriminatorColumn", DISCRIMINATOR_COLUMN)
                        .with("discriminatorValue", DISCRIMINATOR_VALUE))));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.inheritanceStrategy()).isEqualTo(JOINED);
        assertThat(result.discriminatorColumn()).isEqualTo(DISCRIMINATOR_COLUMN);
        assertThat(result.discriminatorValue()).isEqualTo(DISCRIMINATOR_VALUE);
    }

    @Test
    @DisplayName("Should treat a Void parent as no parent at all")
    void shouldTreatVoidParentAsAbsent() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
            .with(ENTITY_ATTR, entityConfig().with(INHERITANCE_ATTR,
                FakeSourceAnnotation.of(INHERITANCE_FQN).with(PARENT_ATTR, "java.lang.Void"))));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.parentFqn()).isEmpty();
    }

    @Test
    @DisplayName("Should read a declared parent type")
    void shouldReadDeclaredParentType() {

        // Arrange
        final FakeSourceType type = voucher().withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
            .with(ENTITY_ATTR, entityConfig().with(INHERITANCE_ATTR,
                FakeSourceAnnotation.of(INHERITANCE_FQN).with(PARENT_ATTR, PARENT_FQN))));

        // Act
        final ResolvedConfig result = SourceEntityConfigReader.read(type, STACK_FQN, ENTITY_ATTR);

        // Assert
        assertThat(result.parentFqn()).isEqualTo(PARENT_FQN);
    }
}
