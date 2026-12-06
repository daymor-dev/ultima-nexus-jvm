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
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator;

/**
 * Framework-default {@link CacheKeyGenerator} that delegates to
 * {@link Object#toString()} on the identifier.
 *
 * <p>
 * Works for every identifier shape the framework supports because
 * identifiers must be {@link Comparable} + {@link Serializable}
 * with a stable {@code toString} contract:
 * </p>
 * <ul>
 * <li>{@link java.util.UUID#toString()} — RFC 4122 canonical
 * 36-character form.</li>
 * <li>{@link Long#toString()} / {@link Integer#toString()} —
 * decimal representation.</li>
 * <li>{@link String} — itself.</li>
 * <li>Strongly-typed wrapper {@code record} types — Java's
 * structural {@code toString} produces a stable representation
 * over the component values.</li>
 * </ul>
 *
 * <p>
 * Non-record custom identifier classes MUST override
 * {@code toString} with a stable, deterministic value for cache
 * correctness — a randomised {@code toString} (the JDK default for
 * a class without an override) would make every lookup a miss.
 * </p>
 *
 * <p>
 * Thread-safe and stateless. Hold a singleton.
 * </p>
 *
 * {@snippet :
 *
 * CacheKeyGenerator<UUID> generator = new EntityCacheKeyGenerator<>();
 *
 * String key = generator.toKey(UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
 * // key == "123e4567-e89b-12d3-a456-426614174000"
 * }
 *
 * @param  <I> the identifier type, {@link Comparable} and
 *             {@link Serializable} like every framework identifier.
 * @author     Malcolm Rozé
 * @see        CacheKeyGenerator#byToString()
 * @since      0.9.0
 */
public final class EntityCacheKeyGenerator<I extends Comparable<? super I> & Serializable>
    implements CacheKeyGenerator<I> {

    @Override
    public String toKey(final I identifier) {

        Objects.requireNonNull(identifier, "identifier");
        return identifier.toString();
    }
}
