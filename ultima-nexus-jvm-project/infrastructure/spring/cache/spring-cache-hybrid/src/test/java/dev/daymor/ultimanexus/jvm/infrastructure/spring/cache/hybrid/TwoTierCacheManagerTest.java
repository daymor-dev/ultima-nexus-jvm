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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TwoTierCacheManager}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class TwoTierCacheManagerTest {

    /** Sample region name shared across all tests in this class. */
    private static final String REGION = "company";

    /** Mocked publisher (HybridCache delegates writes to it). */
    @Mock
    private NearCacheInvalidationPublisher publisher;

    /** Two-tier manager under test, composing two ConcurrentMapCacheManager stand-ins. */
    private TwoTierCacheManager manager;

    @BeforeEach
    void setUp() {

        manager = new TwoTierCacheManager(new ConcurrentMapCacheManager(REGION), new ConcurrentMapCacheManager(REGION),
            publisher);
    }

    @Test
    void shouldReturnHybridCacheInstanceForKnownRegion() {

        final Cache cache = manager.getCache(REGION);

        assertThat(cache).isInstanceOf(HybridCache.class);
    }

    @Test
    void shouldMemoiseHybridCachePerRegion() {

        final Cache first = manager.getCache(REGION);
        final Cache second = manager.getCache(REGION);

        assertThat(first).isSameAs(second);
    }

    @Test
    void shouldExposeUnionOfNearAndFarCacheNames() {

        final String nearRegion = "near-only";
        final String farRegion = "far-only";
        final CacheManager nearOnly = new ConcurrentMapCacheManager(nearRegion);
        final CacheManager farOnly = new ConcurrentMapCacheManager(farRegion);
        final TwoTierCacheManager mixed = new TwoTierCacheManager(nearOnly, farOnly, publisher);

        assertThat(mixed.getCacheNames()).containsExactlyInAnyOrder(nearRegion, farRegion);
    }

    @Test
    void shouldReturnNullWhenNeitherTierKnowsRegion() {

        final CacheManager emptyNear = new ConcurrentMapCacheManager() {

            @Override
            public Cache getCache(final String name) {

                return null;
            }

            @Override
            public java.util.Collection<String> getCacheNames() {

                return List.of();
            }
        };
        final CacheManager emptyFar = new ConcurrentMapCacheManager() {

            @Override
            public Cache getCache(final String name) {

                return null;
            }

            @Override
            public java.util.Collection<String> getCacheNames() {

                return List.of();
            }
        };
        final TwoTierCacheManager empty = new TwoTierCacheManager(emptyNear, emptyFar, publisher);

        assertThat(empty.getCache("unknown")).isNull();
    }
}
