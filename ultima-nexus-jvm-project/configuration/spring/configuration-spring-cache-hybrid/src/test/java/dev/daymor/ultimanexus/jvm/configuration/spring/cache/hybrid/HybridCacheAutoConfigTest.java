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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCacheMetrics;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link HybridCacheAutoConfig} verifying
 * the disabled-by-default + opt-in toggle behaviour.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HybridCacheAutoConfigTest {

    /** Application-context runner including the hybrid auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(HybridCacheAutoConfig.class));

    @Test
    void shouldBackOffByDefaultWhenOptInPropertyAbsent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(TwoTierCacheManager.class));
    }

    @Test
    void shouldBackOffWhenOptInPropertyExplicitlyFalse() {

        runner.withPropertyValues("ultima-nexus.cache.hybrid.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(TwoTierCacheManager.class));
    }

    @Test
    void shouldWireMicrometerBackedMetricsWhenMeterRegistryOnContext() {

        new ApplicationContextRunner().withUserConfiguration(MeterRegistryConfig.class)
            .withConfiguration(AutoConfigurations.of(HybridCacheAutoConfig.HybridCacheMicrometerMetricsConfig.class))
            .run(context -> assertThat(context.getBean(HybridCacheMetrics.class))
                .isInstanceOf(MicrometerHybridCacheMetrics.class));
    }

    @Test
    void shouldFallBackToNoopMetricsWhenMeterRegistryAbsent() {

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(HybridCacheAutoConfig.HybridCacheMicrometerMetricsConfig.class))
            .withBean(HybridCacheMetrics.class, HybridCacheMetrics::noop)
            .run(context -> assertThat(context.getBean(HybridCacheMetrics.class))
                .isNotInstanceOf(MicrometerHybridCacheMetrics.class));
    }

    /**
     * Minimal Spring config registering a {@link SimpleMeterRegistry} so the Micrometer-backed metrics bean activates.
     */
    @Configuration(proxyBeanMethods = false)
    static class MeterRegistryConfig {

        /**
         * Registers a {@link SimpleMeterRegistry} so the
         * Micrometer-backed metrics auto-config activates.
         *
         * @return the meter registry.
         */
        @Bean
        MeterRegistry meterRegistry() {

            return new SimpleMeterRegistry();
        }
    }
}
