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

/**
 * Hybrid two-tier cache adapter for the framework's Spring Cache bridge.
 *
 * <p>
 * Ships a two-tier {@code CacheManager} composing a Caffeine
 * near-cache and a Redis far-cache with cross-node invalidation
 * via Redis pub/sub.
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.TwoTierCacheManager}
 * — the Spring {@code CacheManager} implementation composing
 * near + far per region.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.HybridCache}
 * — the per-region Spring {@code Cache} implementation
 * delegating reads to near-then-far and writes to far-then-near
 * (with cross-node pub/sub notification on writes).</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationPublisher}
 * — the publisher that fires invalidation messages on every
 * write to the configured Redis pub/sub channel.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.NearCacheInvalidationListener}
 * — the listener that receives invalidation messages from
 * other JVMs and evicts the matching entry from this JVM's
 * local near-cache.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid.InvalidationMessage}
 * — the on-the-wire payload (channel-name + serialised key)
 * carried over Redis pub/sub.</li>
 * </ul>
 *
 * <p>
 * The semantics are: reads consult near first, fall through to
 * far on miss (populating near on the way back). Writes invalidate
 * near, write through to far, then publish an invalidation message
 * so every other JVM evicts its own local near copy. Reads on the
 * same JVM after a write therefore see the freshly-written far
 * value (near was just invalidated); reads on other JVMs see the
 * fresh value on next access (their near was invalidated by the
 * pub/sub message).
 * </p>
 *
 * <p>
 * The pub/sub semantics are at-most-once — if a JVM is partitioned
 * from Redis at the moment of an invalidation, it will keep
 * serving the stale near value until its near TTL expires.
 * Applications that cannot tolerate this should drop the near
 * tier (single-tier Redis-only).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import org.jspecify.annotations.NullMarked;
