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

import java.io.Serializable;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCache;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheStatistics;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link SpringEntityCache} backed by Spring's
 * in-memory {@link ConcurrentMapCache} (no provider classpath
 * required).
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringEntityCacheTest {

    /** Region literal for the company entity. */
    private static final String COMPANY_REGION = "company";

    /** Canonical UUID used across cases. */
    private static final UUID COMPANY_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** String form of {@link #COMPANY_ID} — used as the cache key. */
    private static final String COMPANY_KEY = COMPANY_ID.toString();

    /** Sample company name (repeated in several fixtures). */
    private static final String ACME = "Acme";

    /** Secondary cache key used by the {@code evictAll} fixture. */
    private static final String OTHER_KEY = "other-key";

    /** {@code region} component name used in NPE message assertions. */
    private static final String REGION_COMPONENT = "region";

    /** Underlying Spring cache for each test. */
    private Cache delegate;

    /** Bridge under test. */
    private SpringEntityCache<UUID, CompanyEntity> cache;

    @BeforeEach
    void setUp() {

        delegate = new ConcurrentMapCache(COMPANY_REGION);
        cache = SpringEntityCacheTest.<UUID, CompanyEntity>cacheOf(COMPANY_REGION, delegate, CompanyEntity.class);
    }

    @Test
    void shouldExposeConfiguredRegion() {

        assertThat(cache.region()).isEqualTo(COMPANY_REGION);
    }

    @Test
    void shouldReturnEmptyOnMiss() {

        assertThat(cache.get(COMPANY_KEY)).isEmpty();
    }

    @Test
    void shouldReturnCachedValueOnHit() {

        final CompanyEntity stored = new CompanyEntity(COMPANY_ID, ACME);
        delegate.put(COMPANY_KEY, stored);

        assertThat(cache.get(COMPANY_KEY)).contains(stored);
    }

    @Test
    void shouldLoadAndStoreOnMissViaGetOrLoad() {

        final CompanyEntity loaded = new CompanyEntity(COMPANY_ID, ACME);

        final CompanyEntity returned = cache.getOrLoad(COMPANY_KEY, () -> loaded);

        assertThat(returned).isSameAs(loaded);
        assertThat(cache.get(COMPANY_KEY)).contains(loaded);
    }

    @Test
    void shouldNotInvokeLoaderOnHitWithGetOrLoad() {

        final CompanyEntity prepopulated = new CompanyEntity(COMPANY_ID, ACME);
        delegate.put(COMPANY_KEY, prepopulated);
        final AtomicInteger loaderInvocations = new AtomicInteger();

        final CompanyEntity returned = cache.getOrLoad(COMPANY_KEY, () -> {

            loaderInvocations.incrementAndGet();
            return new CompanyEntity(COMPANY_ID, "Should not be returned");
        });

        assertThat(returned).isSameAs(prepopulated);
        assertThat(loaderInvocations.get()).isZero();
    }

    @Test
    void shouldStoreEntryViaPut() {

        final CompanyEntity stored = new CompanyEntity(COMPANY_ID, ACME);

        cache.put(COMPANY_KEY, stored);

        assertThat(delegate.get(COMPANY_KEY, CompanyEntity.class)).isEqualTo(stored);
    }

    @Test
    void shouldRemoveSingleEntryViaEvict() {

        final CompanyEntity stored = new CompanyEntity(COMPANY_ID, ACME);
        delegate.put(COMPANY_KEY, stored);

        cache.evict(COMPANY_KEY);

        assertThat(delegate.get(COMPANY_KEY)).isNull();
    }

    @Test
    void shouldClearRegionViaEvictAll() {

        delegate.put(COMPANY_KEY, new CompanyEntity(COMPANY_ID, ACME));
        delegate.put(OTHER_KEY, new CompanyEntity(UUID.randomUUID(), "Other"));

        cache.evictAll();

        assertThat(delegate.get(COMPANY_KEY)).isNull();
        assertThat(delegate.get(OTHER_KEY)).isNull();
    }

    @Test
    void shouldReturnEmptyStatistics() {

        assertThat(cache.statistics()).isSameAs(CacheStatistics.empty());
    }

    @Test
    void shouldRejectNullRegion() {

        assertThatNullPointerException()
            .isThrownBy(() -> SpringEntityCacheTest.<UUID, CompanyEntity>cacheOf(null, delegate, CompanyEntity.class))
            .withMessage(REGION_COMPONENT);
    }

    @Test
    void shouldRejectBlankRegion() {

        assertThatIllegalArgumentException()
            .isThrownBy(() -> SpringEntityCacheTest.<UUID, CompanyEntity>cacheOf("   ", delegate, CompanyEntity.class))
            .withMessageContaining(REGION_COMPONENT);
    }

    @Test
    void shouldRejectNullDelegate() {

        assertThatNullPointerException()
            .isThrownBy(
                () -> SpringEntityCacheTest.<UUID, CompanyEntity>cacheOf(COMPANY_REGION, null, CompanyEntity.class))
            .withMessage("delegate");
    }

    @Test
    void shouldRejectNullKeyOnGet() {

        assertThatNullPointerException().isThrownBy(() -> cache.get(null)).withMessage("key");
    }

    @Test
    void shouldRejectNullValueOnPut() {

        assertThatNullPointerException().isThrownBy(() -> cache.put(COMPANY_KEY, null)).withMessage("value");
    }

    /**
     * Builds a cache through a generic method whose type arguments the callers spell out: PMD
     * 7.28.0 throws a {@code ConcurrentModificationException} while inferring the type arguments
     * of a {@code SpringEntityCache} constructor call whose second parameter is fixed only by the
     * argument, with or without a diamond. See check-plugins.adoc, 'Known issue:
     * ConcurrentModificationException in type inference'.
     *
     * @param  <I>      the identifier type.
     * @param  <M>      the entity type.
     * @param  region   the region name.
     * @param  delegate the delegate cache.
     * @param  type     the entity class.
     * @return          the cache.
     */
    private static <
        I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> SpringEntityCache<I, M>
        cacheOf(final String region, final Cache delegate, final Class<M> type) {

        return new SpringEntityCache<>(region, delegate, type);
    }

    /**
     * Stub entity used purely as the cache value type.
     *
     * @param id   the company identifier.
     * @param name the company display name.
     */
    private record CompanyEntity(UUID id, String name) implements Identifiable<UUID> {

        @Override
        public UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }
    }
}
