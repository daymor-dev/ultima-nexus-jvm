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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.caffeine;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine.CaffeineCacheCustomizer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link CaffeineCacheAutoConfig} verifying bean
 * registration and back-off behaviour.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CaffeineCacheAutoConfigTest {

    /** Application-context runner including both framework auto-configs + a stub CaffeineCacheManager. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withUserConfiguration(StubCaffeineCacheManagerConfig.class)
            .withConfiguration(AutoConfigurations.of(CacheAutoConfig.class, CaffeineCacheAutoConfig.class));

    @Test
    void shouldRegisterCustomizerWhenEnabled() {

        runner.run(context -> assertThat(context).hasSingleBean(CaffeineCacheCustomizer.class));
    }

    @Test
    void shouldRegisterCacheStatisticsProviderWhenCaffeineCacheManagerPresent() {

        runner.withPropertyValues("ultima-nexus.cache.transaction-aware=false")
            .run(context -> assertThat(context).hasSingleBean(CacheStatisticsProvider.class));
    }

    @Test
    void shouldBackOffWhenCacheDisabled() {

        runner.withPropertyValues("ultima-nexus.cache.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(CaffeineCacheCustomizer.class));
    }

    @Test
    void shouldRespectUserSuppliedCustomizer() {

        runner
            .withBean("ultimaNexusCaffeineCacheCustomizer", CaffeineCacheCustomizer.class,
                () -> new CaffeineCacheCustomizer(Map.of()))
            .run(context -> assertThat(context).hasSingleBean(CaffeineCacheCustomizer.class));
    }

    /** Stub configuration contributing a {@link CaffeineCacheManager} required by {@code @EnableCaching}. */
    @Configuration
    static class StubCaffeineCacheManagerConfig {

        @Bean
        CaffeineCacheManager stubCaffeineCacheManager() {

            return new CaffeineCacheManager();
        }
    }
}
