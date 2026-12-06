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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.redis;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheManager;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatisticsProvider;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis.RedisCacheCustomizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Slice tests for {@link RedisCacheAutoConfig} verifying bean
 * registration and back-off behaviour.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RedisCacheAutoConfigTest {

    /** Application-context runner including both framework auto-configs + a stub RedisCacheManager. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withUserConfiguration(StubRedisCacheManagerConfig.class)
            .withConfiguration(AutoConfigurations.of(CacheAutoConfig.class, RedisCacheAutoConfig.class));

    @Test
    void shouldRegisterCustomizerWhenEnabled() {

        runner.run(context -> assertThat(context).hasSingleBean(RedisCacheCustomizer.class));
    }

    @Test
    void shouldRegisterCacheStatisticsProviderWhenRedisCacheManagerPresent() {

        runner.withPropertyValues("ultima-nexus.cache.transaction-aware=false")
            .run(context -> assertThat(context).hasSingleBean(CacheStatisticsProvider.class));
    }

    @Test
    void shouldBackOffWhenCacheDisabled() {

        runner.withPropertyValues("ultima-nexus.cache.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(RedisCacheCustomizer.class));
    }

    @Test
    void shouldRespectUserSuppliedCustomizer() {

        runner
            .withBean("ultimaNexusRedisCacheCustomizer", RedisCacheCustomizer.class,
                () -> new RedisCacheCustomizer(Map.of()))
            .run(context -> assertThat(context).hasSingleBean(RedisCacheCustomizer.class));
    }

    /** Stub configuration contributing a mocked {@link RedisCacheManager} required by {@code @EnableCaching}. */
    @Configuration
    static class StubRedisCacheManagerConfig {

        @Bean
        RedisCacheManager stubRedisCacheManager() {

            return mock(RedisCacheManager.class);
        }
    }
}
