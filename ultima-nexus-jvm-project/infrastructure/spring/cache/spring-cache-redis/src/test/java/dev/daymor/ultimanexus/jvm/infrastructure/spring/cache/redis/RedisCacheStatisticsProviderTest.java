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

// Vendor-boundary collision: both the framework and Spring Data Redis define a `CacheStatistics` type and Java has no
// `import as`. The framework's type is imported (used in assertions); Spring's is referenced by FQN inline below.

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCache;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link RedisCacheStatisticsProvider}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RedisCacheStatisticsProviderTest {

    /** Region name used by the fixtures. */
    private static final String REGION = "company";

    /** Sample hit count exposed by the Redis cache statistics mock. */
    private static final long SAMPLE_HITS = 12L;

    /** Sample miss count exposed by the Redis cache statistics mock. */
    private static final long SAMPLE_MISSES = 4L;

    /** Sample delete count exposed by the Redis cache statistics mock. */
    private static final long SAMPLE_DELETES = 2L;

    /** Mocked Spring cache manager. */
    @Mock
    private CacheManager cacheManager;

    /** Mocked Redis cache for {@link #REGION}. */
    @Mock
    private RedisCache redisCache;

    /** Mocked non-Redis Spring cache used to prove the {@code instanceof RedisCache} guard. */
    @Mock
    private Cache nonRedisCache;

    /** Mocked Redis statistics returned by {@link RedisCache#getStatistics()}. */
    @Mock
    private org.springframework.data.redis.cache.CacheStatistics redisStats;

    /** Provider under test. */
    private RedisCacheStatisticsProvider provider;

    @BeforeEach
    void setUp() {

        provider = new RedisCacheStatisticsProvider(cacheManager);
    }

    @Test
    void shouldExposeRedisAsBackendName() {

        assertThat(provider.backend()).isEqualTo(RedisCacheStatisticsProvider.BACKEND_NAME);
    }

    @Test
    void shouldRejectNullCacheManager() {

        assertThatNullPointerException().isThrownBy(() -> new RedisCacheStatisticsProvider(null));
    }

    @Test
    void shouldEnumerateRegisteredRegions() {

        given(cacheManager.getCacheNames()).willReturn(List.of(REGION));

        assertThat(provider.regionNames()).containsExactly(REGION);
    }

    @Test
    void shouldReturnEmptyForUnknownRegion() {

        given(cacheManager.getCacheNames()).willReturn(List.of(REGION));

        assertThat(provider.statisticsFor("missing")).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenManagerListsRegionButGetCacheReturnsNull() {

        given(cacheManager.getCacheNames()).willReturn(List.of(REGION));
        given(cacheManager.getCache(REGION)).willReturn(null);

        assertThat(provider.statisticsFor(REGION)).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenRegisteredRegionIsBackedByNonRedisCache() {

        given(cacheManager.getCacheNames()).willReturn(List.of(REGION));
        given(cacheManager.getCache(REGION)).willReturn(nonRedisCache);

        assertThat(provider.statisticsFor(REGION)).isEmpty();
    }

    @Test
    void shouldDelegateToRedisCacheStatistics() {

        given(cacheManager.getCacheNames()).willReturn(List.of(REGION));
        given(cacheManager.getCache(REGION)).willReturn(redisCache);
        given(redisCache.getStatistics()).willReturn(redisStats);
        given(redisStats.getHits()).willReturn(SAMPLE_HITS);
        given(redisStats.getMisses()).willReturn(SAMPLE_MISSES);
        given(redisStats.getDeletes()).willReturn(SAMPLE_DELETES);

        final Optional<CacheStatistics> snapshot = provider.statisticsFor(REGION);

        assertThat(snapshot).isPresent();
        final CacheStatistics actual = snapshot.orElseThrow();
        assertThat(actual.hits()).isEqualTo(SAMPLE_HITS);
        assertThat(actual.misses()).isEqualTo(SAMPLE_MISSES);
        assertThat(actual.evictions()).isEqualTo(SAMPLE_DELETES);
        assertThat(actual.size()).isEqualTo(CacheStatistics.UNKNOWN_SIZE);
    }
}
