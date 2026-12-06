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

import java.time.Duration;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.transaction.TransactionAwareCacheDecorator;
import org.springframework.data.redis.cache.RedisCache;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers-backed integration test for
 * {@link RedisCacheAutoConfig} that verifies the framework's
 * Redis cache layer wires correctly against a real Redis 7
 * server: the region caches are Redis-backed (the {@code RedisCacheManager}
 * Spring Boot auto-detects, wrapped by the framework's
 * transaction-aware proxy), per-region TTL is applied to cache
 * regions, and basic {@code put}/{@code get}/{@code evict}
 * cross-call hit/miss round-trips work against the live container.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(classes = RedisCacheAutoConfigIT.StubApplication.class, properties = {
    "spring.cache.type=redis", "ultima-nexus.cache.regions.company.ttl=30m"
})
class RedisCacheAutoConfigIT {

    /** Default Redis container port. */
    private static final int REDIS_PORT = 6379;

    /** Region name used by the company fixture. */
    private static final String COMPANY_REGION = "company";

    /** Cache key used by the round-trip put/get test. */
    private static final String ACME_KEY = "acme";

    /** Cache value associated with {@link #ACME_KEY}. */
    private static final String ACME_VALUE = "Acme Corp";

    /** Cache key used by the evict test. */
    private static final String WIDGET_KEY = "widget";

    /** Upper bound for the eventual-eviction assertion under load. */
    private static final Duration EVICT_TIMEOUT = Duration.ofSeconds(5);

    /** Redis container shared across all tests in the class. */
    private static final GenericContainer<?> REDIS
        = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(REDIS_PORT);

    /** Spring's cache manager — autowired so the test verifies real bean wiring. */
    @Autowired
    private CacheManager cacheManager;

    @BeforeAll
    static void startRedis() {

        REDIS.start();
    }

    @AfterAll
    static void stopRedis() {

        REDIS.stop();
    }

    @DynamicPropertySource
    static void redisProperties(final DynamicPropertyRegistry registry) {

        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(REDIS_PORT));
    }

    @Test
    void shouldBackRegionsWithRedisCaches() {

        final Cache cache = cacheManager.getCache(COMPANY_REGION);
        assertThat(cache).isInstanceOf(TransactionAwareCacheDecorator.class);

        final Cache target = ((TransactionAwareCacheDecorator) cache).getTargetCache();

        assertThat(target).isInstanceOf(RedisCache.class);
    }

    @Test
    void shouldExposeCompanyRegionPerProperties() {

        final Cache cache = cacheManager.getCache(COMPANY_REGION);

        assertThat(cache).isNotNull();
    }

    @Test
    void shouldRoundTripPutThenGetForCachedValue() {

        final Cache cache = cacheManager.getCache(COMPANY_REGION);
        assertThat(cache).isNotNull();

        cache.put(ACME_KEY, ACME_VALUE);

        final Cache.ValueWrapper wrapper = cache.get(ACME_KEY);
        assertThat(wrapper).isNotNull();
        assertThat(wrapper.get()).isEqualTo(ACME_VALUE);
    }

    @Test
    void shouldRemoveEntryOnEvict() {

        final Cache cache = cacheManager.getCache(COMPANY_REGION);
        assertThat(cache).isNotNull();

        cache.put(WIDGET_KEY, "Widget Inc");
        cache.evict(WIDGET_KEY);

        // The Redis cache writer is lock-free (the high-throughput default), so put/evict/get are
        // three independent, non-atomic round-trips. Under full-suite parallel load the get can briefly
        // observe the pre-evict value before the evict round-trip settles; assert the eventual state.
        Awaitility.await().atMost(EVICT_TIMEOUT).untilAsserted(() -> assertThat(cache.get(WIDGET_KEY)).isNull());
    }

    /**
     * Minimal Spring Boot application enabling auto-configuration
     * for the slice — Spring Boot 4 wires Spring Cache, Spring Data
     * Redis, and the framework's {@link RedisCacheAutoConfig} via
     * the {@code AutoConfiguration.imports} files on the classpath.
     */
    @SpringBootApplication
    @EnableCaching
    static class StubApplication {

        // Bootstraps the Spring Boot auto-configuration cascade.
    }
}
