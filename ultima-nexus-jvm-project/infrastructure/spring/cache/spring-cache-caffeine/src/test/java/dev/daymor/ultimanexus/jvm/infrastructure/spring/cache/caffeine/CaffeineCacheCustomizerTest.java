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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.caffeine;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link CaffeineCacheCustomizer}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CaffeineCacheCustomizerTest {

    /** Region name used by the company fixture. */
    private static final String COMPANY_REGION = "company";

    /** Region name used by the company-all fixture. */
    private static final String COMPANY_ALL_REGION = "company-all";

    /** Sample TTL applied to the company region. */
    private static final Duration COMPANY_TTL = Duration.ofMinutes(30L);

    /** Sample size cap applied to the company region. */
    private static final Long COMPANY_SIZE = 5_000L;

    /** Secondary TTL applied to the company-all region. */
    private static final Duration COMPANY_ALL_TTL = Duration.ofMinutes(5L);

    /** Secondary size cap applied to the company-all region. */
    private static final Long COMPANY_ALL_SIZE = 100L;

    @Test
    void shouldRegisterCustomCacheForEachConfiguredRegion() {

        final Map<String, CaffeineRegionSpec> perRegion = new LinkedHashMap<>();
        perRegion.put(COMPANY_REGION, new CaffeineRegionSpec(COMPANY_TTL, COMPANY_SIZE));
        perRegion.put(COMPANY_ALL_REGION, new CaffeineRegionSpec(COMPANY_ALL_TTL, COMPANY_ALL_SIZE));
        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(perRegion);
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        final Cache company = manager.getCache(COMPANY_REGION);
        final Cache companyAll = manager.getCache(COMPANY_ALL_REGION);
        assertThat(company).isNotNull();
        assertThat(companyAll).isNotNull();
        assertThat(manager.getCacheNames()).contains(COMPANY_REGION, COMPANY_ALL_REGION);
    }

    @Test
    void shouldBeNoOpWhenPerRegionMapIsEmpty() {

        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(Map.of());
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        assertThat(manager.getCacheNames()).isEmpty();
    }

    @Test
    void shouldHandleSpecWithoutTtl() {

        final Map<String, CaffeineRegionSpec> perRegion
            = Map.of(COMPANY_REGION, new CaffeineRegionSpec(null, COMPANY_SIZE));
        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(perRegion);
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        assertThat(manager.getCache(COMPANY_REGION)).isNotNull();
    }

    @Test
    void shouldHandleSpecWithoutMaximumSize() {

        final Map<String, CaffeineRegionSpec> perRegion
            = Map.of(COMPANY_REGION, new CaffeineRegionSpec(COMPANY_TTL, null));
        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(perRegion);
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        assertThat(manager.getCache(COMPANY_REGION)).isNotNull();
    }

    @Test
    void shouldHandleFullyUnboundedSpec() {

        final Map<String, CaffeineRegionSpec> perRegion = Map.of(COMPANY_REGION, new CaffeineRegionSpec(null, null));
        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(perRegion);
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        assertThat(manager.getCache(COMPANY_REGION)).isNotNull();
    }

    @Test
    void shouldDefensivelyCopyPerRegionMap() {

        final Map<String, CaffeineRegionSpec> mutableInput = new LinkedHashMap<>();
        mutableInput.put(COMPANY_REGION, new CaffeineRegionSpec(COMPANY_TTL, COMPANY_SIZE));
        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(mutableInput);
        mutableInput.put(COMPANY_ALL_REGION, new CaffeineRegionSpec(COMPANY_ALL_TTL, COMPANY_ALL_SIZE));
        final CaffeineCacheManager manager = new CaffeineCacheManager();

        customizer.customize(manager);

        assertThat(manager.getCacheNames()).containsExactly(COMPANY_REGION);
    }

    @Test
    void shouldRejectNullPerRegionMap() {

        assertThatNullPointerException().isThrownBy(() -> new CaffeineCacheCustomizer(null)).withMessage("perRegion");
    }

    @Test
    void shouldRejectNullCacheManager() {

        final CaffeineCacheCustomizer customizer = new CaffeineCacheCustomizer(Map.of());

        assertThatNullPointerException().isThrownBy(() -> customizer.customize(null)).withMessage("cacheManager");
    }
}
