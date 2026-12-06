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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache.hybrid;

import java.time.Duration;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationListener;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Testcontainers-backed integration test verifying the
 * cross-node near-cache invalidation contract: two
 * {@link TwoTierCacheManager} instances sharing one Redis
 * (simulating two JVMs); a write on instance A invalidates
 * instance B's local Caffeine near-cache via the framework's
 * Redis pub/sub channel.
 *
 * <p>
 * This is the most distinct piece of the hybrid cache's correctness
 * contract — pub/sub is fire-and-forget and async, so the
 * eviction is asserted via {@code Awaitility} with a short
 * polling interval and bounded wait.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HybridCacheCrossNodeInvalidationIT {

    /** Default Redis container port. */
    private static final int REDIS_PORT = 6379;

    /** Cache region used in the test. */
    private static final String REGION = "company";

    /** Pub/sub channel name used by both simulated JVMs. */
    private static final String CHANNEL = "ultima-nexus.cache.invalidate";

    /** Cache key used by the test. */
    private static final String KEY = "acme";

    /** Cache value placed via instance A. */
    private static final String VALUE_A = "value-from-a";

    /** Cache value placed via instance B before the cross-node eviction. */
    private static final String VALUE_B = "stale-from-b";

    /** Secondary key used to verify region-wide clear semantics. */
    private static final String OTHER_KEY = "other";

    /** Max time to wait for the cross-node eviction message to arrive. */
    private static final Duration EVICTION_TIMEOUT = Duration.ofSeconds(5L);

    /** Polling interval while waiting for the cross-node eviction. */
    private static final Duration POLL_INTERVAL = Duration.ofMillis(50L);

    /** Redis container shared across all tests in this class. */
    private static final GenericContainer<?> REDIS
        = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(REDIS_PORT);

    /** Simulated JVM A — owns a TwoTierCacheManager + listener. */
    private SimulatedNode nodeA;

    /** Simulated JVM B — owns a separate TwoTierCacheManager + listener. */
    private SimulatedNode nodeB;

    @BeforeAll
    static void startRedis() {

        REDIS.start();
    }

    @AfterAll
    static void stopRedis() {

        REDIS.stop();
    }

    @BeforeEach
    void setUpNodes() {

        nodeA = new SimulatedNode();
        nodeB = new SimulatedNode();
    }

    @AfterEach
    void tearDownNodes() {

        nodeA.close();
        nodeB.close();
    }

    @Test
    void shouldEvictRemoteNearCacheOnLocalWrite() {

        final Cache cacheA = nodeA.cacheManager.getCache(REGION);
        final Cache cacheB = nodeB.cacheManager.getCache(REGION);
        assertThat(cacheA).isNotNull();
        assertThat(cacheB).isNotNull();
        nodeB.nearCacheManager.getCache(REGION).put(KEY, VALUE_B);
        assertThat(nodeB.nearCacheManager.getCache(REGION).get(KEY)).isNotNull();

        cacheA.put(KEY, VALUE_A);

        assertEventually(() -> nodeB.nearCacheManager.getCache(REGION).get(KEY) == null);
    }

    @Test
    void shouldEvictRemoteNearCacheOnLocalRegionWideClear() {

        final Cache cacheA = nodeA.cacheManager.getCache(REGION);
        assertThat(cacheA).isNotNull();
        nodeB.nearCacheManager.getCache(REGION).put(KEY, VALUE_B);
        nodeB.nearCacheManager.getCache(REGION).put(OTHER_KEY, "other-value");

        cacheA.clear();

        assertEventually(() -> nodeB.nearCacheManager.getCache(REGION).get(KEY) == null
            && nodeB.nearCacheManager.getCache(REGION).get(OTHER_KEY) == null);
    }

    private static void assertEventually(final BooleanSupplier condition) {

        final long deadline = System.nanoTime() + EVICTION_TIMEOUT.toNanos();

        while (System.nanoTime() < deadline) {

            if (condition.getAsBoolean()) {

                return;
            }

            try {

                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (final InterruptedException ex) {

                Thread.currentThread().interrupt();
                throw new AssertionError("interrupted while waiting for cross-node eviction", ex);
            }
        }
        throw new AssertionError("cross-node eviction did not occur within " + EVICTION_TIMEOUT);
    }

    /** Encapsulates a simulated JVM's hybrid cache wiring. */
    private static final class SimulatedNode implements AutoCloseable {

        /** Lettuce connection factory owned by this simulated JVM. */
        private final LettuceConnectionFactory connectionFactory;

        /** The JVM's local Caffeine near-cache manager. */
        private final CaffeineCacheManager nearCacheManager;

        /** The JVM's view of the shared Redis far-cache. */
        private final RedisCacheManager farCacheManager;

        /** The composite cache manager generated services would consult. */
        private final TwoTierCacheManager cacheManager;

        /** The Redis pub/sub container subscribing this JVM's listener. */
        private final RedisMessageListenerContainer listenerContainer;

        private SimulatedNode() {

            connectionFactory = new LettuceConnectionFactory(REDIS.getHost(), REDIS.getMappedPort(REDIS_PORT));
            connectionFactory.afterPropertiesSet();
            final StringRedisTemplate redisTemplate = new StringRedisTemplate(connectionFactory);
            redisTemplate.afterPropertiesSet();
            nearCacheManager = new CaffeineCacheManager(REGION);
            farCacheManager = RedisCacheManager.builder((RedisConnectionFactory) connectionFactory).build();
            final UUID origin = UUID.randomUUID();
            final NearCacheInvalidationPublisher publisher
                = new NearCacheInvalidationPublisher(redisTemplate, CHANNEL, origin);
            cacheManager = new TwoTierCacheManager(nearCacheManager, farCacheManager, publisher);
            final NearCacheInvalidationListener listener = new NearCacheInvalidationListener(nearCacheManager, origin);
            listenerContainer = new RedisMessageListenerContainer();
            listenerContainer.setConnectionFactory(connectionFactory);
            listenerContainer.addMessageListener(listener, new PatternTopic(CHANNEL));
            listenerContainer.afterPropertiesSet();
            listenerContainer.start();
        }

        @Override
        public void close() {

            listenerContainer.stop();
            connectionFactory.destroy();
        }
    }
}
