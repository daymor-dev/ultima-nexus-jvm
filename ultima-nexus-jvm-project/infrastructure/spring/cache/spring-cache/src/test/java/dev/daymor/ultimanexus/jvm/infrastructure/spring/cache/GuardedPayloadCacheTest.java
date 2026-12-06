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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.support.NoOpCacheManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link GuardedPayloadCache}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GuardedPayloadCacheTest {

    /** The cache region of the rows. */
    private static final String REGION = "account";

    /** The start of every payload the loaders build. */
    private static final String ROW = "row-";

    /** The payload the first load builds. */
    private static final String FIRST = ROW + 1;

    /** The payload loaded after a failed load. */
    private static final String RECOVERED = "recovered";

    /** The identifier of the row. */
    private static final Long ID = 7L;

    @Test
    void shouldLoadOnceAndServeTheStoredPayloadAfterwards() {

        final CacheManager manager = new ConcurrentMapCacheManager(REGION);
        final AtomicInteger loads = new AtomicInteger();

        final String first = GuardedPayloadCache.load(manager, REGION, ID, () -> ROW + loads.incrementAndGet());
        final String second = GuardedPayloadCache.load(manager, REGION, ID, () -> ROW + loads.incrementAndGet());

        assertThat(first).isEqualTo(FIRST);
        assertThat(second).as("the stored payload is served, the loader is not asked again").isEqualTo(FIRST);
        assertThat(loads).hasValue(1);
    }

    @Test
    void shouldKeepPayloadsOfDifferentRowsApart() {

        final CacheManager manager = new ConcurrentMapCacheManager(REGION);

        assertThat(GuardedPayloadCache.load(manager, REGION, 1L, () -> "one")).isEqualTo("one");
        assertThat(GuardedPayloadCache.load(manager, REGION, 2L, () -> "two")).isEqualTo("two");
    }

    @Test
    void shouldLoadEveryTimeWhenTheCacheManagerKnowsNoSuchRegion() {

        final ConcurrentMapCacheManager manager = new ConcurrentMapCacheManager();
        manager.setCacheNames(List.of("other"));
        final AtomicInteger loads = new AtomicInteger();

        GuardedPayloadCache.load(manager, REGION, ID, loads::incrementAndGet);
        GuardedPayloadCache.load(manager, REGION, ID, loads::incrementAndGet);

        assertThat(loads).hasValue(2);
    }

    @Test
    void shouldLoadEveryTimeWhenTheCacheStoresNothing() {

        final AtomicInteger loads = new AtomicInteger();

        GuardedPayloadCache.load(new NoOpCacheManager(), REGION, ID, loads::incrementAndGet);
        GuardedPayloadCache.load(new NoOpCacheManager(), REGION, ID, loads::incrementAndGet);

        assertThat(loads).hasValue(2);
    }

    @Test
    void shouldRethrowTheLoadersFailureAsItWasThrown() {

        final CacheManager manager = new ConcurrentMapCacheManager(REGION);
        final IllegalStateException failure = new IllegalStateException("gone");

        assertThatThrownBy(() -> GuardedPayloadCache.load(manager, REGION, ID, () -> {

            throw failure;
        })).isSameAs(failure);
        assertThat(GuardedPayloadCache.load(manager, REGION, ID, () -> RECOVERED)).as("a failed load stores nothing")
            .isEqualTo(RECOVERED);
    }
}
