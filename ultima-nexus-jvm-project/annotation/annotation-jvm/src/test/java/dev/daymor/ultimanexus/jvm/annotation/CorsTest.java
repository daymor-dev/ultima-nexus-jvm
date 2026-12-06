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
 * Unit tests for {@link Cors} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CorsTest {

    /** Attribute name constant. */
    private static final String ATTR_ORIGINS = "origins";

    /** Attribute name constant. */
    private static final String ATTR_METHODS = "methods";

    /** Attribute name constant. */
    private static final String ATTR_HEADERS = "headers";

    /** Attribute name constant. */
    private static final String ATTR_ALLOW_CREDENTIALS = "allowCredentials";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = Cors.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldHaveEmptyTargetForNestedAnnotationUseOnly() {

            final Target target = Cors.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).isEmpty();
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultOriginsToEmptyArray() throws NoSuchMethodException {

            assertThat(Cors.class.getDeclaredMethod(ATTR_ORIGINS).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultMethodsToEmptyArray() throws NoSuchMethodException {

            assertThat(Cors.class.getDeclaredMethod(ATTR_METHODS).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultHeadersToEmptyArray() throws NoSuchMethodException {

            assertThat(Cors.class.getDeclaredMethod(ATTR_HEADERS).getDefaultValue()).isEqualTo(new String[0]);
        }

        @Test
        void shouldDefaultAllowCredentialsToFalse() throws NoSuchMethodException {

            assertThat(Cors.class.getDeclaredMethod(ATTR_ALLOW_CREDENTIALS).getDefaultValue()).isEqualTo(false);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(Cors.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_ORIGINS, ATTR_METHODS, ATTR_HEADERS, ATTR_ALLOW_CREDENTIALS);
        }
    }
}
