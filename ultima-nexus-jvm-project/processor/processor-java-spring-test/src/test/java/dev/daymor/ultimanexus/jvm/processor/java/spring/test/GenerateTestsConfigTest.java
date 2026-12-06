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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GenerateTestsConfig} and its nested
 * {@link GenerateTestsConfig.TestProfileConfig}.
 *
 * <p>
 * Validates the {@link GenerateTestsConfig#defaults()} /
 * {@link GenerateTestsConfig#disabled()} factories, the
 * {@link GenerateTestsConfig#anyEnabled()} top-level emission gate,
 * and the nested profile's defaults.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsConfigTest {

    /** Sample JUnit tag used to assert defensive-copy semantics. */
    private static final String FAST_TAG = "fast";

    /** Sample Spring profile used to assert defensive-copy semantics. */
    private static final String TEST_PROFILE = "test";

    @Test
    @DisplayName("defaults() enables unit, integration, functional, dataBuilder; disables performance")
    void shouldEnableEverythingExceptPerformanceWhenDefaultsRequested() {

        final GenerateTestsConfig config = GenerateTestsConfig.defaults();

        assertThat(config.unit()).isTrue();
        assertThat(config.integration()).isTrue();
        assertThat(config.functional()).isTrue();
        assertThat(config.dataBuilder()).isTrue();
        assertThat(config.performance()).isFalse();
        assertThat(config.frontendLogic()).isTrue();
        assertThat(config.frontendRender()).isTrue();
        assertThat(config.frontendFullstack()).isTrue();
        assertThat(config.anyFrontend()).isTrue();
        assertThat(config.anyEnabled()).isTrue();
    }

    @Test
    @DisplayName("disabled() turns every suite off and reports !anyEnabled")
    void shouldDisableEverySuiteWhenDisabledRequested() {

        final GenerateTestsConfig config = GenerateTestsConfig.disabled();

        assertThat(config.unit()).isFalse();
        assertThat(config.integration()).isFalse();
        assertThat(config.functional()).isFalse();
        assertThat(config.dataBuilder()).isFalse();
        assertThat(config.performance()).isFalse();
        assertThat(config.anyEnabled()).isFalse();
    }

    @Test
    @DisplayName("profile defaults: empty tags, no parallel, reuse on, JMH 1/3/5")
    void shouldUseFrameworkProfileDefaultsWhenNoOverride() {

        final GenerateTestsConfig.TestProfileConfig profile = GenerateTestsConfig.TestProfileConfig.defaults();

        assertThat(profile.junitTags()).isEmpty();
        assertThat(profile.parallel()).isFalse();
        assertThat(profile.reuseTestcontainer()).isTrue();
        assertThat(profile.jmhForks()).isEqualTo(GenerateTestsConfig.TestProfileConfig.DEFAULT_JMH_FORKS);
        assertThat(profile.jmhWarmupIterations()).isEqualTo(GenerateTestsConfig.TestProfileConfig.DEFAULT_JMH_WARMUP);
        assertThat(profile.jmhMeasurementIterations())
            .isEqualTo(GenerateTestsConfig.TestProfileConfig.DEFAULT_JMH_MEASUREMENT);
    }

    @Test
    @DisplayName("profile canonical constructor defensively copies junitTags")
    void shouldDefensivelyCopyJunitTagsOnConstruction() {

        final List<String> mutable = new ArrayList<>(List.of(FAST_TAG));
        final GenerateTestsConfig.TestProfileConfig profile
            = new GenerateTestsConfig.TestProfileConfig(mutable, List.of(), false, true, 1, 3, 5);
        mutable.add("slow");
        assertThat(profile.junitTags()).containsExactly(FAST_TAG);
    }

    @Test
    @DisplayName("profile canonical constructor defensively copies activeProfiles")
    void shouldDefensivelyCopyActiveProfilesOnConstruction() {

        final List<String> mutable = new ArrayList<>(List.of(TEST_PROFILE));
        final GenerateTestsConfig.TestProfileConfig profile
            = new GenerateTestsConfig.TestProfileConfig(List.of(), mutable, false, true, 1, 3, 5);
        mutable.add("secured");
        assertThat(profile.activeProfiles()).containsExactly(TEST_PROFILE);
    }
}
