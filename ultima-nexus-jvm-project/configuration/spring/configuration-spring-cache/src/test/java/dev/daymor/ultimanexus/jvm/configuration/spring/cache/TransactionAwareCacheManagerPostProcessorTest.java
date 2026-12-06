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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for
 * {@link TransactionAwareCacheManagerPostProcessor} verifying that
 * (1) every plain {@code CacheManager} bean is wrapped in
 * {@link TransactionAwareCacheManagerProxy}; (2) the wrap is
 * idempotent (an already-wrapped manager is returned unchanged);
 * (3) non-{@code CacheManager} beans are returned unchanged; and
 * (4) the wrapped proxy delegates lookups to the original
 * manager's cache regions.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TransactionAwareCacheManagerPostProcessorTest {

    /** Bean name passed to the post-processor under test (not material to the assertions). */
    private static final String BEAN_NAME = "cacheManager";

    /** Cache region used to verify the wrap delegates correctly. */
    private static final String REGION = "company";

    /** Bean name used in the unrelated-bean test. */
    private static final String UNRELATED_NAME = "unrelated";

    /** Subject under test — shared across cases (stateless). */
    private final TransactionAwareCacheManagerPostProcessor processor = new TransactionAwareCacheManagerPostProcessor();

    @Test
    void shouldWrapPlainCacheManagerInTransactionAwareProxy() {

        final ConcurrentMapCacheManager delegate = new ConcurrentMapCacheManager(REGION);

        final Object processed = processor.postProcessAfterInitialization(delegate, BEAN_NAME);

        assertThat(processed).isInstanceOf(TransactionAwareCacheManagerProxy.class);
    }

    @Test
    void shouldReturnAlreadyWrappedCacheManagerUnchanged() {

        final ConcurrentMapCacheManager delegate = new ConcurrentMapCacheManager(REGION);
        final TransactionAwareCacheManagerProxy preWrapped = new TransactionAwareCacheManagerProxy(delegate);

        final Object processed = processor.postProcessAfterInitialization(preWrapped, BEAN_NAME);

        assertThat(processed).isSameAs(preWrapped);
    }

    @Test
    void shouldReturnNonCacheManagerBeanUnchanged() {

        final String unrelated = "not-a-cache-manager";

        final Object processed = processor.postProcessAfterInitialization(unrelated, UNRELATED_NAME);

        assertThat(processed).isSameAs(unrelated);
    }

    @Test
    void shouldExposeOriginalCacheRegionsThroughTheWrap() {

        final ConcurrentMapCacheManager delegate = new ConcurrentMapCacheManager(REGION);

        final CacheManager wrapped = (CacheManager) processor.postProcessAfterInitialization(delegate, BEAN_NAME);

        assertThat(wrapped.getCacheNames()).contains(REGION);
        assertThat(wrapped.getCache(REGION)).isNotNull();
    }
}
