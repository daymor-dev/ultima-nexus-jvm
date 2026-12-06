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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityConfig} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityConfigTest {

    /** Attribute name constant. */
    private static final String ATTR_TABLE_NAME = "tableName";

    /** Attribute name constant. */
    private static final String ATTR_ENTITY_SUFFIX = "entitySuffix";

    /** Attribute name constant. */
    private static final String ATTR_PACKAGE_NAME = "packageName";

    /** Attribute name constant. */
    private static final String ATTR_VERSIONED = "versioned";

    /** Attribute name constant. */
    private static final String ATTR_AUDITABLE = "auditable";

    /** Attribute name constant. */
    private static final String ATTR_SOFT_DELETE = "softDelete";

    /** Attribute name constant. */
    private static final String ATTR_INHERITANCE = "inheritance";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = EntityConfig.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldHaveEmptyTarget() {

            final Target target = EntityConfig.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).isEmpty();
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultTableNameToEmpty() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_TABLE_NAME).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultEntitySuffixToEntity() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_ENTITY_SUFFIX).getDefaultValue()).isEqualTo("Entity");
        }

        @Test
        void shouldDefaultPackageNameToEmpty() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_PACKAGE_NAME).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultVersionedToFalse() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_VERSIONED).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultAuditableToFalse() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_AUDITABLE).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultSoftDeleteToFalse() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_SOFT_DELETE).getDefaultValue()).isEqualTo(false);
        }

        @Test
        void shouldDefaultInheritanceToAnnotation() throws NoSuchMethodException {

            assertThat(EntityConfig.class.getDeclaredMethod(ATTR_INHERITANCE).getDefaultValue())
                .isInstanceOf(InheritanceConfig.class);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExpectedAttributes() {

            assertThat(EntityConfig.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_TABLE_NAME, ATTR_ENTITY_SUFFIX, ATTR_PACKAGE_NAME, ATTR_VERSIONED,
                    ATTR_AUDITABLE, ATTR_SOFT_DELETE, ATTR_INHERITANCE);
        }
    }
}
