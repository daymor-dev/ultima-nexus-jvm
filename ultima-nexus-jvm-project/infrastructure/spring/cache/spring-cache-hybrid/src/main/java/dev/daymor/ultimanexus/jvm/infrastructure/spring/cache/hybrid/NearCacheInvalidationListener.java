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

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;

/**
 * Listens for near-cache invalidation messages published on the
 * framework's Redis pub/sub channel and evicts the matching key
 * from this JVM's local Caffeine near-cache.
 *
 * <p>
 * Drops self-published messages (where
 * {@link InvalidationMessage#origin()} equals the listener's own
 * {@code origin}) — preventing a write on JVM A from triggering
 * a redundant local-near eviction on JVM A.
 * </p>
 *
 * <p>
 * Resolves the near-cache via the supplied
 * {@link CaffeineCacheManager} bean (the hybrid auto-config
 * builds one explicitly so the two-tier composite can hold
 * references to both tiers separately from Spring's primary
 * cache manager).
 * </p>
 *
 * <p>
 * Malformed messages are swallowed (logged at WARN by the
 * caller) — there is no remediation a listener can take at
 * runtime.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    InvalidationMessage
 * @see    NearCacheInvalidationPublisher
 * @since  0.9.0
 */
public final class NearCacheInvalidationListener implements MessageListener {

    /** The local near-cache manager whose entries this listener evicts on incoming messages. */
    private final CaffeineCacheManager nearCacheManager;

    /** This JVM's instance identifier — used to drop self-published messages. */
    private final UUID origin;

    /** Counter recorder; defaults to a no-op when no {@code MeterRegistry} is on the context. */
    private final HybridCacheMetrics metrics;

    /**
     * Creates a listener bound to the local near-cache manager
     * and this JVM's instance identifier with no-op metrics.
     *
     * @param nearCacheManager the local Caffeine cache manager.
     * @param origin           this JVM's instance identifier.
     */
    public NearCacheInvalidationListener(final CaffeineCacheManager nearCacheManager, final UUID origin) {

        this(nearCacheManager, origin, HybridCacheMetrics.noop());
    }

    /**
     * Creates a listener bound to the local near-cache manager,
     * this JVM's instance identifier, and a per-tier metrics
     * recorder.
     *
     * @param nearCacheManager the local Caffeine cache manager.
     * @param origin           this JVM's instance identifier.
     * @param metrics          the per-tier metrics recorder.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Spring Cache beans are intentionally shared singletons")
    public NearCacheInvalidationListener(
        final CaffeineCacheManager nearCacheManager, final UUID origin, final HybridCacheMetrics metrics) {

        Objects.requireNonNull(nearCacheManager, "nearCacheManager");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(metrics, "metrics");
        this.nearCacheManager = nearCacheManager;
        this.origin = origin;
        this.metrics = metrics;
    }

    @Override
    public void onMessage(final Message message, final byte @Nullable [] pattern) {

        final InvalidationMessage decoded;

        try {

            decoded = InvalidationMessage.decode(new String(message.getBody(), StandardCharsets.UTF_8));
        } catch (final IllegalArgumentException ex) {

            return;
        }

        if (origin.equals(decoded.origin())) {

            return;
        }
        final Cache near = nearCacheManager.getCache(decoded.region());

        if (near == null) {

            return;
        }
        metrics.recordInvalidationReceived(decoded.region());
        final String key = decoded.key();

        if (key == null) {

            near.clear();
        } else {

            near.evict(key);
        }
    }
}
