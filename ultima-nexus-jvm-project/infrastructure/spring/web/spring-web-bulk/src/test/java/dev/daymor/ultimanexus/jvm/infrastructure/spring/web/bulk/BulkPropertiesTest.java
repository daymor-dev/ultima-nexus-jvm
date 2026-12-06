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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkProperties}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkPropertiesTest {

    /** A bespoke item-count cap used by the projection test. */
    private static final int CUSTOM_MAX_ITEMS = 50;

    /** A bespoke affected-row cap used by the projection test. */
    private static final int CUSTOM_MAX_ROWS = 7000;

    /** A multi-status code value that is neither 207 nor 200. */
    private static final int BAD_MULTI_STATUS = 418;

    /** Body-driven sub-path segment fixture. */
    private static final String PATH = "bulk";

    @Test
    void shouldExposeConservativeDefaultsWhenDefaultsRequested() {

        final BulkProperties properties = BulkProperties.defaults();

        assertThat(properties.defaultStrategy()).isEqualTo(BulkStrategy.PARTIAL);
        assertThat(properties.defaultStrictHandling()).isFalse();
        assertThat(properties.pathSegment()).isEqualTo(BulkProperties.DEFAULT_PATH_SEGMENT);
        assertThat(properties.multiStatusCode()).isEqualTo(BulkProperties.DEFAULT_MULTI_STATUS_CODE);
        assertThat(properties.safetyPolicies().maxItemsPerRequest()).isEqualTo(BulkProperties.DEFAULT_MAX_ITEMS);
        assertThat(properties.safetyPolicies().maxAffectedRows()).isEqualTo(BulkProperties.DEFAULT_MAX_AFFECTED_ROWS);
        assertThat(properties.safetyPolicies().idempotencyRequiredPolicy()).isEqualTo(BulkSafety.OFF);
        assertThat(properties.dryRunEnabled()).isTrue();
        assertThat(properties.safetyPolicies().filterRequiredPolicyByOp())
            .containsEntry(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE)
            .containsEntry(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE)
            .containsEntry(BulkOperation.UPDATE_FILTERED, BulkSafety.WARN)
            .doesNotContainKeys(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL);
    }

    @Test
    void shouldClampItemCountCapToCeilingWhenProjectingLimits() {

        final BulkProperties properties = new BulkProperties(BulkStrategy.PARTIAL, false, PATH,
            BulkProperties.DEFAULT_MULTI_STATUS_CODE, new BulkSafetyPolicies(BulkProperties.ITEM_CAP_CEILING * 5,
                BulkProperties.DEFAULT_MAX_AFFECTED_ROWS, Map.of(), BulkSafety.OFF),
            true);

        assertThat(properties.toBulkLimits().maxItems()).isEqualTo(BulkProperties.ITEM_CAP_CEILING);
    }

    @Test
    void shouldProjectOntoBulkLimitsWhenAsked() {

        final BulkProperties properties = new BulkProperties(BulkStrategy.PARTIAL, false, PATH,
            BulkProperties.DEFAULT_MULTI_STATUS_CODE, new BulkSafetyPolicies(CUSTOM_MAX_ITEMS, CUSTOM_MAX_ROWS,
                Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE), BulkSafety.WARN),
            true);

        final BulkLimits limits = properties.toBulkLimits();

        assertThat(limits.maxItems()).isEqualTo(CUSTOM_MAX_ITEMS);
        assertThat(limits.maxAffectedRows()).isEqualTo(CUSTOM_MAX_ROWS);
        assertThat(limits.idempotencyRequiredPolicy()).isEqualTo(BulkSafety.WARN);
        assertThat(limits.filterRequiredPolicyFor(BulkOperation.DELETE_ALL)).isEqualTo(BulkSafety.ENFORCE);
        assertThat(limits.filterRequiredPolicyFor(BulkOperation.SAVE_ALL)).isEqualTo(BulkSafety.OFF);
    }

    @Test
    void shouldRejectMultiStatusCodeOtherThan207Or200() {

        assertThatThrownBy(() -> new BulkProperties(BulkStrategy.PARTIAL, false, PATH, BAD_MULTI_STATUS,
            new BulkSafetyPolicies(BulkProperties.DEFAULT_MAX_ITEMS, BulkProperties.DEFAULT_MAX_AFFECTED_ROWS, Map.of(),
                BulkSafety.OFF),
            true)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("multiStatusCode");
    }

    @Test
    void shouldRejectBlankPathSegment() {

        assertThatThrownBy(
            () -> new BulkProperties(BulkStrategy.PARTIAL, false, "  ", BulkProperties.DEFAULT_MULTI_STATUS_CODE,
                new BulkSafetyPolicies(BulkProperties.DEFAULT_MAX_ITEMS, BulkProperties.DEFAULT_MAX_AFFECTED_ROWS,
                    Map.of(), BulkSafety.OFF),
                true))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("pathSegment");
    }

    @Test
    void shouldRejectNonPositiveCapsInSafetyPolicies() {

        assertThatThrownBy(
            () -> new BulkSafetyPolicies(0, BulkProperties.DEFAULT_MAX_AFFECTED_ROWS, Map.of(), BulkSafety.OFF))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("maxItemsPerRequest");
    }

    @Test
    void shouldReturnSelfWhenEntityOverridesAreAllInheritSentinels() {

        final BulkProperties properties = BulkProperties.defaults();

        assertThat(properties.withEntityOverrides(-1, -1, BulkSafety.INHERIT, BulkSafety.INHERIT)).isSameAs(properties);
    }

    @Test
    void shouldLayerEntityCapOverridesOverApplicationDefaults() {

        final BulkProperties overridden = BulkProperties.defaults()
            .withEntityOverrides(CUSTOM_MAX_ITEMS, CUSTOM_MAX_ROWS, BulkSafety.INHERIT, BulkSafety.INHERIT);

        assertThat(overridden.safetyPolicies().maxItemsPerRequest()).isEqualTo(CUSTOM_MAX_ITEMS);
        assertThat(overridden.safetyPolicies().maxAffectedRows()).isEqualTo(CUSTOM_MAX_ROWS);
        assertThat(overridden.safetyPolicies().filterRequiredPolicyByOp()).containsEntry(BulkOperation.DELETE_ALL,
            BulkSafety.ENFORCE);
        assertThat(overridden.safetyPolicies().idempotencyRequiredPolicy()).isEqualTo(BulkSafety.OFF);
        assertThat(overridden.defaultStrategy()).isEqualTo(BulkStrategy.PARTIAL);
        assertThat(overridden.pathSegment()).isEqualTo(BulkProperties.DEFAULT_PATH_SEGMENT);
    }

    @Test
    void shouldApplyUniformFilterPolicyToPredicateScopedOperationsAndIdempotencyOverride() {

        final BulkProperties overridden
            = BulkProperties.defaults().withEntityOverrides(-1, -1, BulkSafety.ENFORCE, BulkSafety.ENFORCE);

        assertThat(overridden.safetyPolicies().maxItemsPerRequest()).isEqualTo(BulkProperties.DEFAULT_MAX_ITEMS);
        assertThat(overridden.safetyPolicies().idempotencyRequiredPolicy()).isEqualTo(BulkSafety.ENFORCE);
        assertThat(overridden.safetyPolicies().filterRequiredPolicyByOp())
            .containsEntry(BulkOperation.UPDATE_FILTERED, BulkSafety.ENFORCE)
            .containsEntry(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE)
            .doesNotContainKeys(BulkOperation.SAVE_ALL, BulkOperation.UPDATE_ALL);
    }
}
