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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.redis;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager.RedisCacheManagerBuilder;

import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link RedisCacheCustomizer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RedisCacheCustomizerTest {

    /** Region name used by the company fixture. */
    private static final String COMPANY_REGION = "company";

    /** Region name used by the company-all fixture. */
    private static final String COMPANY_ALL_REGION = "company-all";

    /** Sample TTL applied to the company region. */
    private static final Duration COMPANY_TTL = Duration.ofMinutes(30L);

    /** Secondary TTL applied to the company-all region. */
    private static final Duration COMPANY_ALL_TTL = Duration.ofMinutes(5L);

    /** Mocked builder verifying configuration registration calls. */
    @Mock
    private RedisCacheManagerBuilder builder;

    @Test
    void shouldRegisterPerRegionConfigurationForEachConfiguredRegion() {

        final Map<String, RedisRegionSpec> perRegion = new LinkedHashMap<>();
        perRegion.put(COMPANY_REGION, new RedisRegionSpec(COMPANY_TTL));
        perRegion.put(COMPANY_ALL_REGION, new RedisRegionSpec(COMPANY_ALL_TTL));
        final RedisCacheCustomizer customizer = new RedisCacheCustomizer(perRegion);
        given(builder.withCacheConfiguration(any(String.class), any(RedisCacheConfiguration.class)))
            .willReturn(builder);

        customizer.customize(builder);

        then(builder).should().withCacheConfiguration(eq(COMPANY_REGION), any(RedisCacheConfiguration.class));
        then(builder).should().withCacheConfiguration(eq(COMPANY_ALL_REGION), any(RedisCacheConfiguration.class));
    }

    @Test
    void shouldOnlyEnableStatisticsWhenPerRegionMapIsEmpty() {

        final RedisCacheCustomizer customizer = new RedisCacheCustomizer(Map.of());

        customizer.customize(builder);

        then(builder).should().enableStatistics();
        then(builder).shouldHaveNoMoreInteractions();
    }

    @Test
    void shouldEnableStatisticsAlongsidePerRegionConfiguration() {

        final RedisCacheCustomizer customizer
            = new RedisCacheCustomizer(Map.of(COMPANY_REGION, new RedisRegionSpec(COMPANY_TTL)));
        given(builder.withCacheConfiguration(any(String.class), any(RedisCacheConfiguration.class)))
            .willReturn(builder);

        customizer.customize(builder);

        then(builder).should().enableStatistics();
    }

    @Test
    void shouldApplyTtlWhenSpecTtlIsNonNull() {

        final Map<String, RedisRegionSpec> perRegion = Map.of(COMPANY_REGION, new RedisRegionSpec(COMPANY_TTL));
        final RedisCacheCustomizer customizer = new RedisCacheCustomizer(perRegion);
        given(builder.withCacheConfiguration(any(String.class), any(RedisCacheConfiguration.class)))
            .willReturn(builder);

        customizer.customize(builder);

        then(builder).should()
            .withCacheConfiguration(eq(COMPANY_REGION),
                argThat(config -> COMPANY_TTL.equals(config.getTtlFunction().getTimeToLive(new Object(), null))));
    }

    @Test
    void shouldDefensivelyCopyPerRegionMap() {

        final Map<String, RedisRegionSpec> mutableInput = new LinkedHashMap<>();
        mutableInput.put(COMPANY_REGION, new RedisRegionSpec(COMPANY_TTL));
        final RedisCacheCustomizer customizer = new RedisCacheCustomizer(mutableInput);
        mutableInput.put(COMPANY_ALL_REGION, new RedisRegionSpec(COMPANY_ALL_TTL));
        given(builder.withCacheConfiguration(any(String.class), any(RedisCacheConfiguration.class)))
            .willReturn(builder);

        customizer.customize(builder);

        then(builder).should().enableStatistics();
        then(builder).should().withCacheConfiguration(eq(COMPANY_REGION), any(RedisCacheConfiguration.class));
        then(builder).shouldHaveNoMoreInteractions();
    }

    @Test
    void shouldRejectNullPerRegionMap() {

        assertThatNullPointerException().isThrownBy(() -> new RedisCacheCustomizer(null)).withMessage("perRegion");
    }

    @Test
    void shouldRejectNullBuilder() {

        final RedisCacheCustomizer customizer = new RedisCacheCustomizer(Map.of());

        assertThatNullPointerException().isThrownBy(() -> customizer.customize(null)).withMessage("builder");
    }
}
