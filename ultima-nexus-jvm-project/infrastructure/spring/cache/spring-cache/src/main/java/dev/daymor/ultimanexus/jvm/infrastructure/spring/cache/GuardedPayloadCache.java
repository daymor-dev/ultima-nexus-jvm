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

import java.util.Objects;
import java.util.function.Supplier;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;

/**
 * Serves the payload of a row from the cache, after the caller's access to the row has been decided live.
 *
 * <p>
 * The rows of an {@code @OwnedBy} or {@code @TenantScoped} entity differ by caller: whether a caller may read a row
 * depends on its owner, on read grants, on publication and on the tenant, all of which change outside the cached row.
 * A cache keyed by the identifier alone would serve a row to a caller the persistence layer would refuse, and no key
 * can follow every change of what decides access. So the generated service asks the persistence layer, on every read,
 * whether the caller may read the row (which applies the owner scope and the tenant confinement and never reads the
 * cache), and only then asks this class for the payload. The payload is the same for every caller who may read the
 * row, so one entry per row serves them all, and a revoked grant, a transferred row or an erased owner takes effect
 * on the next read.
 * </p>
 *
 * {@snippet :
 *
 * if (!outputPort.existsById(id)) {
 *
 *     throw new NotFoundException(Account.class, id);
 * }
 * Account account = GuardedPayloadCache.load(cacheManager, "account", id, () -> delegate.findById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringEntityCache
 * @since  0.9.0
 */
public final class GuardedPayloadCache {

    private GuardedPayloadCache() {

        // Not instantiable
    }

    /**
     * Returns the payload stored under the key, loading and storing it on a miss.
     *
     * <p>
     * Concurrent misses on one key load once. A region the cache manager does not know is not an error: the payload is
     * loaded and not stored, as an application that configured no such cache gets no caching. A failure of the loader
     * reaches the caller as the loader threw it.
     * </p>
     *
     * @param  <K>     the key type.
     * @param  <V>     the payload type.
     * @param  manager the application's cache manager.
     * @param  region  the cache region of the entity's rows.
     * @param  key     the row's identifier.
     * @param  loader  loads the payload from the persistence layer.
     * @return         the payload, never {@code null}.
     */
    @SuppressFBWarnings(
        value = "THROWS_METHOD_THROWS_RUNTIMEEXCEPTION",
        justification = "The loader's own unchecked failure is handed back to the caller as it was thrown; the cache "
            + "wraps it in ValueRetrievalException only to cross its callback.")
    public static <
        K, V> V load(final CacheManager manager, final String region, final K key, final Supplier<V> loader) {

        Objects.requireNonNull(key, "key");
        final Cache cache = manager.getCache(region);

        if (cache == null) {

            return loader.get();
        }

        try {

            return Objects.requireNonNull(cache.get(key, loader::get));
        } catch (final Cache.ValueRetrievalException failure) {

            throw unwrap(failure);
        }
    }

    private static RuntimeException unwrap(final Cache.ValueRetrievalException failure) {

        final @Nullable Throwable cause = failure.getCause();

        if (cause instanceof final RuntimeException runtime) {

            return runtime;
        }

        if (cause instanceof final Error error) {

            throw error;
        }
        return failure;
    }
}
