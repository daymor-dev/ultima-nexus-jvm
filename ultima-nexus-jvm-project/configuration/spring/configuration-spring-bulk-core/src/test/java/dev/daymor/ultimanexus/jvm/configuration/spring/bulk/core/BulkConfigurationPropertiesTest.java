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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure-record unit tests for the {@link BulkConfigurationProperties}
 * compact constructor that verify each fallback branch fires when the
 * matching component is absent ({@code null} / zero / blank). Regression
 * here would silently let invalid property values through, breaking
 * downstream consumers that assume the framework defaults are always
 * present.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkConfigurationPropertiesTest {

    /** A non-default strategy used to prove a supplied value is preserved. */
    private static final BulkStrategy NON_DEFAULT_STRATEGY = BulkStrategy.ALL_OR_NOTHING;

    /** A non-default segment used to prove a supplied value is preserved. */
    private static final String NON_DEFAULT_SEGMENT = "batch";

    @Test
    void shouldApplyDefaultStrategyWhenComponentNull() {

        // Arrange / Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(null, false, NON_DEFAULT_SEGMENT,
            BulkProperties.DEFAULT_MULTI_STATUS_CODE, true, BulkSafetyConfigurationProperties.defaults());

        // Assert
        assertThat(properties.defaultStrategy()).isEqualTo(BulkStrategy.PARTIAL);
    }

    @Test
    void shouldApplyDefaultPathSegmentWhenComponentBlank() {

        // Arrange / Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, false,
            "  ", BulkProperties.DEFAULT_MULTI_STATUS_CODE, true, BulkSafetyConfigurationProperties.defaults());

        // Assert
        assertThat(properties.pathSegment()).isEqualTo(BulkProperties.DEFAULT_PATH_SEGMENT);
    }

    @Test
    void shouldApplyDefaultPathSegmentWhenComponentNull() {

        // Arrange / Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, false,
            null, BulkProperties.DEFAULT_MULTI_STATUS_CODE, true, BulkSafetyConfigurationProperties.defaults());

        // Assert
        assertThat(properties.pathSegment()).isEqualTo(BulkProperties.DEFAULT_PATH_SEGMENT);
    }

    @Test
    void shouldApplyDefaultMultiStatusCodeWhenComponentZero() {

        // Arrange / Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, false,
            NON_DEFAULT_SEGMENT, 0, true, BulkSafetyConfigurationProperties.defaults());

        // Assert
        assertThat(properties.multiStatusCode()).isEqualTo(BulkProperties.DEFAULT_MULTI_STATUS_CODE);
    }

    @Test
    void shouldApplyDefaultSafetyWhenComponentNull() {

        // Arrange / Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, false,
            NON_DEFAULT_SEGMENT, BulkProperties.DEFAULT_MULTI_STATUS_CODE, true, null);

        // Assert
        assertThat(properties.safety()).isNotNull();
        assertThat(properties.safety().maxItemsPerRequest()).isEqualTo(BulkProperties.DEFAULT_MAX_ITEMS);
        assertThat(properties.safety().maxAffectedRows()).isEqualTo(BulkProperties.DEFAULT_MAX_AFFECTED_ROWS);
    }

    @Test
    void shouldPreserveSuppliedValuesWhenAllProvided() {

        // Arrange
        final BulkSafetyConfigurationProperties safety = BulkSafetyConfigurationProperties.defaults();

        // Act
        final BulkConfigurationProperties properties = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, true,
            NON_DEFAULT_SEGMENT, BulkProperties.DEFAULT_MULTI_STATUS_CODE, false, safety);

        // Assert
        assertThat(properties.defaultStrategy()).isEqualTo(NON_DEFAULT_STRATEGY);
        assertThat(properties.defaultStrictHandling()).isTrue();
        assertThat(properties.pathSegment()).isEqualTo(NON_DEFAULT_SEGMENT);
        assertThat(properties.isDryRunEnabled()).isFalse();
        assertThat(properties.safety()).isSameAs(safety);
    }

    @Test
    void shouldReturnDryRunTrueByDefaultWhenComponentNull() {

        // Arrange / Act
        final BulkConfigurationProperties properties
            = new BulkConfigurationProperties(NON_DEFAULT_STRATEGY, false, NON_DEFAULT_SEGMENT,
                BulkProperties.DEFAULT_MULTI_STATUS_CODE, null, BulkSafetyConfigurationProperties.defaults());

        // Assert
        assertThat(properties.isDryRunEnabled()).isTrue();
    }
}
