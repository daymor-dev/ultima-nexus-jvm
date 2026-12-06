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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GenerateEntity} verifying annotation metadata
 * (retention, target) and attribute structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateEntityTest {

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = GenerateEntity.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = GenerateEntity.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareValueAttribute() throws NoSuchMethodException {

            final Method method = GenerateEntity.class.getDeclaredMethod("value");
            assertThat(method.getReturnType()).isEqualTo(EntityConfig.class);
        }

        @Test
        void shouldHaveExactlyOneAttribute() {

            final Method[] methods = GenerateEntity.class.getDeclaredMethods();
            assertThat(methods).hasSize(1);
        }
    }
}
