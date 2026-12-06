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

package dev.daymor.ultimanexus.jvm.configuration.spring.filter;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FilterConfigurationProperties} verifying
 * the compact-constructor normalisation and the {@code defaults()}
 * factory.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilterConfigurationPropertiesTest {

    /** Custom criteria-cap value used by the override test. */
    private static final int CUSTOM_MAX_CRITERIA = 128;

    /** Custom IN-cap value used by the override test. */
    private static final int CUSTOM_MAX_IN = 200;

    @Test
    void shouldExposeBothCapsViaDefaultsFactory() {

        final FilterConfigurationProperties properties = FilterConfigurationProperties.defaults();

        assertThat(properties.maxFilterCriteria()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_FILTER_CRITERIA);
        assertThat(properties.maxInClauseSize()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_IN_CLAUSE_SIZE);
    }

    @Test
    void shouldNormaliseZeroOrNegativeCriteriaCapToDefault() {

        final FilterConfigurationProperties zero = new FilterConfigurationProperties(0, CUSTOM_MAX_IN);
        final FilterConfigurationProperties negative = new FilterConfigurationProperties(-1, CUSTOM_MAX_IN);

        assertThat(zero.maxFilterCriteria()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_FILTER_CRITERIA);
        assertThat(negative.maxFilterCriteria()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_FILTER_CRITERIA);
    }

    @Test
    void shouldNormaliseZeroOrNegativeInClauseCapToDefault() {

        final FilterConfigurationProperties zero = new FilterConfigurationProperties(CUSTOM_MAX_CRITERIA, 0);
        final FilterConfigurationProperties negative = new FilterConfigurationProperties(CUSTOM_MAX_CRITERIA, -100);

        assertThat(zero.maxInClauseSize()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_IN_CLAUSE_SIZE);
        assertThat(negative.maxInClauseSize()).isEqualTo(FilterConfigurationProperties.DEFAULT_MAX_IN_CLAUSE_SIZE);
    }

    @Test
    void shouldKeepUserSuppliedPositiveValues() {

        final FilterConfigurationProperties properties
            = new FilterConfigurationProperties(CUSTOM_MAX_CRITERIA, CUSTOM_MAX_IN);

        assertThat(properties.maxFilterCriteria()).isEqualTo(CUSTOM_MAX_CRITERIA);
        assertThat(properties.maxInClauseSize()).isEqualTo(CUSTOM_MAX_IN);
    }
}
