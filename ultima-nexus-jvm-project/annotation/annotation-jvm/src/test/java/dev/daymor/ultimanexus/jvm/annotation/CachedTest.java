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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link Cached} verifying annotation metadata
 * and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachedTest {

    /** Attribute name constant. */
    private static final String ATTR_TTL = "ttl";

    /** Attribute name constant. */
    private static final String ATTR_REGION_PREFIX = "regionPrefix";

    /** Attribute name constant. */
    private static final String ATTR_JPA = "jpa";

    /** Attribute name constant. */
    private static final String ATTR_SERVICE = "service";

    /** Attribute name constant. */
    private static final String ATTR_OPERATIONS = "operations";

    /** Attribute name constant. */
    private static final String ATTR_STAMPEDE_PROTECTION = "stampedeProtection";

    /** Attribute name constant. */
    private static final String ATTR_CACHE_NULLS = "cacheNulls";

    /** Attribute name constant. */
    private static final String ATTR_HTTP_CACHE_CONTROL = "httpCacheControl";

    /**
     * Total number of attributes declared by {@link Cached}. The seven-record-component cap does NOT apply to
     * annotations (it constrains records only), so {@code @Cached} is free to declare beyond seven.
     */
    private static final int EXPECTED_ATTRIBUTE_COUNT = 8;

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            // Source retention would erase this annotation from the class file of any bundling
            // annotation carrying it, leaving a jar-shipped bundle with no configuration to read.
            final Retention retention = Cached.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypesAndAnnotations() {

            // A bundling annotation carries this one, so it must be applicable to one.
            final Target target = Cached.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactlyInAnyOrder(ElementType.TYPE, ElementType.ANNOTATION_TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultTtlToEmptyString() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_TTL).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultRegionPrefixToEmptyString() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_REGION_PREFIX).getDefaultValue()).isEqualTo("");
        }

        @Test
        void shouldDefaultJpaToOn() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_JPA).getDefaultValue()).isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultServiceToOn() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_SERVICE).getDefaultValue()).isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultOperationsToCacheOperationsAnnotationInstance() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_OPERATIONS).getDefaultValue())
                .isInstanceOf(CacheOperations.class);
        }

        @Test
        void shouldDefaultStampedeProtectionToTrue() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_STAMPEDE_PROTECTION).getDefaultValue()).isEqualTo(true);
        }

        @Test
        void shouldDefaultCacheNullsToTrue() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_CACHE_NULLS).getDefaultValue()).isEqualTo(true);
        }

        @Test
        void shouldDefaultHttpCacheControlToAuto() throws NoSuchMethodException {

            assertThat(Cached.class.getDeclaredMethod(ATTR_HTTP_CACHE_CONTROL).getDefaultValue())
                .isEqualTo(HttpCachePolicy.AUTO);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(Cached.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_TTL, ATTR_REGION_PREFIX, ATTR_JPA, ATTR_SERVICE, ATTR_OPERATIONS,
                    ATTR_STAMPEDE_PROTECTION, ATTR_CACHE_NULLS, ATTR_HTTP_CACHE_CONTROL);
        }

        @Test
        void shouldDeclareExpectedAttributeCount() {

            assertThat(Cached.class.getDeclaredMethods()).hasSize(EXPECTED_ATTRIBUTE_COUNT);
        }
    }
}
