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
 * Unit tests for {@link Bulk} verifying annotation metadata and
 * attribute defaults.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkTest {

    /** Attribute name constant. */
    private static final String ATTR_OPERATIONS = "operations";

    /** Attribute name constant. */
    private static final String ATTR_DEFAULT_STRATEGY = "defaultStrategy";

    /** Attribute name constant. */
    private static final String ATTR_MAX_ITEMS_PER_REQUEST = "maxItemsPerRequest";

    /** Attribute name constant. */
    private static final String ATTR_MAX_AFFECTED_ROWS = "maxAffectedRows";

    /** Attribute name constant. */
    private static final String ATTR_FILTER_REQUIRED_POLICY = "filterRequiredPolicy";

    /** Attribute name constant. */
    private static final String ATTR_IDEMPOTENCY_REQUIRED = "idempotencyRequired";

    /** Attribute name constant. */
    private static final String ATTR_DRY_RUN_ENABLED = "dryRunEnabled";

    @Nested
    class MetadataTests {

        @Test
        void shouldHaveClassRetention() {

            final Retention retention = Bulk.class.getAnnotation(Retention.class);
            assertThat(retention).isNotNull();
            assertThat(retention.value()).isEqualTo(RetentionPolicy.CLASS);
        }

        @Test
        void shouldTargetTypeOnly() {

            final Target target = Bulk.class.getAnnotation(Target.class);
            assertThat(target).isNotNull();
            assertThat(target.value()).containsExactly(ElementType.TYPE);
        }
    }

    @Nested
    class DefaultValueTests {

        @Test
        void shouldDefaultOperationsToSafePublicApiSet() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_OPERATIONS).getDefaultValue()).isEqualTo(new BulkOperation[] {
                BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
                BulkOperation.DELETE_FILTERED
            });
        }

        @Test
        void shouldDefaultStrategyToPartial() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_DEFAULT_STRATEGY).getDefaultValue())
                .isEqualTo(BulkStrategy.PARTIAL);
        }

        @Test
        void shouldDefaultMaxItemsPerRequestToInheritSentinel() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_MAX_ITEMS_PER_REQUEST).getDefaultValue()).isEqualTo(-1);
        }

        @Test
        void shouldDefaultMaxAffectedRowsToInheritSentinel() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_MAX_AFFECTED_ROWS).getDefaultValue()).isEqualTo(-1);
        }

        @Test
        void shouldDefaultFilterRequiredPolicyToInherit() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_FILTER_REQUIRED_POLICY).getDefaultValue())
                .isEqualTo(BulkSafety.INHERIT);
        }

        @Test
        void shouldDefaultIdempotencyRequiredToInherit() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_IDEMPOTENCY_REQUIRED).getDefaultValue())
                .isEqualTo(BulkSafety.INHERIT);
        }

        @Test
        void shouldDefaultDryRunEnabledToTrue() throws NoSuchMethodException {

            assertThat(Bulk.class.getDeclaredMethod(ATTR_DRY_RUN_ENABLED).getDefaultValue()).isEqualTo(true);
        }
    }

    @Nested
    class AttributeTests {

        @Test
        void shouldDeclareExactlySevenAttributes() {

            assertThat(Bulk.class.getDeclaredMethods()).extracting("name")
                .containsExactlyInAnyOrder(ATTR_OPERATIONS, ATTR_DEFAULT_STRATEGY, ATTR_MAX_ITEMS_PER_REQUEST,
                    ATTR_MAX_AFFECTED_ROWS, ATTR_FILTER_REQUIRED_POLICY, ATTR_IDEMPOTENCY_REQUIRED,
                    ATTR_DRY_RUN_ENABLED);
        }
    }
}
