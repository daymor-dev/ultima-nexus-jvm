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
 * Unit tests for {@link CacheOperations} verifying annotation
 * metadata and attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheOperationsTest {

    /** Attribute name constant. */
    private static final String ATTR_FIND_BY_ID = "findById";

    /** Attribute name constant. */
    private static final String ATTR_FIND_ALL = "findAll";

    /** Attribute name constant. */
    private static final String ATTR_EXISTS_BY_ID = "existsById";

    /** Attribute name constant. */
    private static final String ATTR_AGGREGATE = "aggregate";

    /** Attribute name constant. */
    private static final String ATTR_COUNT = "count";

    /** The expected per-operation toggle count. */
    private static final int EXPECTED_ATTRIBUTE_COUNT = 5;

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = CacheOperations.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldDeclareEmptyTargetSoOnlyUsableAsNestedAnnotationValue() {

            final Target target = CacheOperations.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).isEmpty();
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultFindByIdToOn() throws NoSuchMethodException {

            assertThat(CacheOperations.class.getDeclaredMethod(ATTR_FIND_BY_ID).getDefaultValue())
                .isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultFindAllToOn() throws NoSuchMethodException {

            assertThat(CacheOperations.class.getDeclaredMethod(ATTR_FIND_ALL).getDefaultValue())
                .isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultExistsByIdToOn() throws NoSuchMethodException {

            assertThat(CacheOperations.class.getDeclaredMethod(ATTR_EXISTS_BY_ID).getDefaultValue())
                .isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultAggregateToOn() throws NoSuchMethodException {

            assertThat(CacheOperations.class.getDeclaredMethod(ATTR_AGGREGATE).getDefaultValue())
                .isEqualTo(CacheTier.ON);
        }

        @Test
        void shouldDefaultCountToOn() throws NoSuchMethodException {

            assertThat(CacheOperations.class.getDeclaredMethod(ATTR_COUNT).getDefaultValue()).isEqualTo(CacheTier.ON);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlyTheExpectedAttributeSet() {

            assertThat(CacheOperations.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_FIND_BY_ID, ATTR_FIND_ALL, ATTR_EXISTS_BY_ID, ATTR_AGGREGATE,
                    ATTR_COUNT);
        }

        @Test
        void shouldDeclareFiveAttributesWithinFrameworkCap() {

            assertThat(CacheOperations.class.getDeclaredMethods()).hasSize(EXPECTED_ATTRIBUTE_COUNT);
        }
    }
}
