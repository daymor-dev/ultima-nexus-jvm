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

import java.io.IOException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link HybridCache} using
 * {@link ConcurrentMapCache} as a stand-in for both tiers
 * (the contract being exercised is the read/write delegation
 * pattern, not the underlying cache implementation).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class HybridCacheTest {

    /** Cache region name shared across all tests in this class. */
    private static final String REGION = "company";

    /** Cache key shared across all tests in this class. */
    private static final String KEY = "k";

    /** Sample value used to populate the near-cache in tests. */
    private static final String NEAR_VALUE = "near-value";

    /** Sample value used to populate the far-cache in tests. */
    private static final String FAR_VALUE = "far-value";

    /** Sample value used to verify the loader path. */
    private static final String LOADED_VALUE = "loaded-value";

    /** Stand-in for the Caffeine-backed near-cache. */
    private Cache near;

    /** Stand-in for the Redis-backed far-cache. */
    private Cache far;

    /** Mocked publisher verifying invalidations fire on writes. */
    @Mock
    private NearCacheInvalidationPublisher publisher;

    /** Hybrid cache under test. */
    private HybridCache hybrid;

    @BeforeEach
    void setUp() {

        near = new ConcurrentMapCache(REGION + "-near");
        far = new ConcurrentMapCache(REGION + "-far");
        hybrid = new HybridCache(REGION, near, far, publisher);
    }

    @Test
    void shouldReturnFromNearWhenNearHasEntry() {

        near.put(KEY, NEAR_VALUE);
        far.put(KEY, FAR_VALUE);

        final Cache.ValueWrapper wrapper = hybrid.get(KEY);

        assertThat(wrapper).isNotNull();
        assertThat(wrapper.get()).isEqualTo(NEAR_VALUE);
    }

    @Test
    void shouldFallThroughToFarWhenNearMisses() {

        far.put(KEY, FAR_VALUE);

        final Cache.ValueWrapper wrapper = hybrid.get(KEY);

        assertThat(wrapper).isNotNull();
        assertThat(wrapper.get()).isEqualTo(FAR_VALUE);
    }

    @Test
    void shouldPopulateNearOnFarHit() {

        far.put(KEY, FAR_VALUE);

        hybrid.get(KEY);

        final Cache.ValueWrapper nearWrapper = near.get(KEY);
        assertThat(nearWrapper).isNotNull();
        assertThat(nearWrapper.get()).isEqualTo(FAR_VALUE);
    }

    @Test
    void shouldReturnNullWhenBothMiss() {

        final Cache.ValueWrapper wrapper = hybrid.get("absent");

        assertThat(wrapper).isNull();
    }

    @Test
    void shouldWriteThroughToFarOnPut() {

        hybrid.put(KEY, "v");

        final Cache.ValueWrapper wrapper = far.get(KEY);
        assertThat(wrapper).isNotNull();
        assertThat(wrapper.get()).isEqualTo("v");
    }

    @Test
    void shouldInvalidateLocalNearOnPut() {

        near.put(KEY, "stale");

        hybrid.put(KEY, "fresh");

        assertThat(near.get(KEY)).isNull();
    }

    @Test
    void shouldPublishKeySpecificInvalidationOnPut() {

        hybrid.put(KEY, "v");

        then(publisher).should().publish(REGION, KEY);
    }

    @Test
    void shouldEvictFromBothTiersOnEvict() {

        near.put(KEY, "n");
        far.put(KEY, "f");

        hybrid.evict(KEY);

        assertThat(near.get(KEY)).isNull();
        assertThat(far.get(KEY)).isNull();
    }

    @Test
    void shouldPublishKeySpecificInvalidationOnEvict() {

        hybrid.evict(KEY);

        then(publisher).should().publish(REGION, KEY);
    }

    @Test
    void shouldClearBothTiersOnClear() {

        near.put("k1", "n1");
        far.put("k1", "f1");
        far.put("k2", "f2");

        hybrid.clear();

        assertThat(near.get("k1")).isNull();
        assertThat(far.get("k1")).isNull();
        assertThat(far.get("k2")).isNull();
    }

    @Test
    void shouldPublishRegionWideInvalidationOnClear() {

        hybrid.clear();

        then(publisher).should().publish(REGION, null);
    }

    @Test
    void shouldExposeConfiguredRegionName() {

        assertThat(hybrid.getName()).isEqualTo(REGION);
    }

    @Test
    void shouldLoadValueViaLoaderWhenBothTiersMiss() {

        final String loaded = hybrid.get(KEY, () -> LOADED_VALUE);

        assertThat(loaded).isEqualTo(LOADED_VALUE);
        assertThat(far.get(KEY)).isNotNull();
    }

    @Test
    void shouldThrowIllegalStateExceptionWhenCachedValueDoesNotMatchRequestedType() {

        near.put(KEY, NEAR_VALUE);

        assertThatIllegalStateException().isThrownBy(() -> hybrid.get(KEY, Integer.class))
            .withMessageContaining(Integer.class.getName());
    }

    @Test
    void shouldWrapLoaderExceptionInValueRetrievalExceptionWhenBothTiersMiss() {

        final IOException loaderFailure = new IOException("boom");

        assertThatExceptionOfType(Cache.ValueRetrievalException.class).isThrownBy(() -> hybrid.get(KEY, () -> {

            throw loaderFailure;
        })).withCause(loaderFailure);
    }
}
