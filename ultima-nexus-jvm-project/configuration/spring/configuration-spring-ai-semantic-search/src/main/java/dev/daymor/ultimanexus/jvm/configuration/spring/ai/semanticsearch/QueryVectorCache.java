/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * A bounded cache of query vectors, keyed by embedding model, tenant and normalised query text.
 *
 * <p>
 * The vector of a text depends on nothing but the text and the model, so it is the same for every caller of a tenant
 * and the cache is shared by all of them: scope enters the search afterwards, in the ranking. Tenants never share an
 * entry, so whether, and how quickly, one tenant's query is answered never tells another tenant what was asked there.
 * The key holds the model name, the tenant and the query text, no caller identity. The cache is bounded by size and by
 * time to live, so a flood of
 * distinct queries cannot grow it, and a concurrent request for a vector already being embedded joins that embedding
 * instead of starting a second metered call. A failed embedding is not kept.
 * </p>
 *
 * {@snippet :
 *
 * QueryVectorCache cache = new QueryVectorCache(1_000, Duration.ofHours(1));
 *
 * Mono<float[]> vector = cache.vector("my-model", "acme", "sad songs", () -> embed("sad songs"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class QueryVectorCache {

    /** Runs of white space. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** Separates the model from the text in a key; neither can contain it. */
    private static final char SEPARATOR = '\u0000';

    /** The vectors by key. */
    private final AsyncCache<String, float[]> vectors;

    /**
     * Creates a cache.
     *
     * @param maxSize the most vectors kept; positive.
     * @param ttl     how long a vector is kept; positive.
     */
    public QueryVectorCache(final long maxSize, final Duration ttl) {

        this(maxSize, ttl, System::nanoTime);
    }

    /**
     * Creates a cache with its own clock, for tests.
     *
     * @param maxSize the most vectors kept; positive.
     * @param ttl     how long a vector is kept; positive.
     * @param nanos   the clock in nanoseconds.
     */
    QueryVectorCache(final long maxSize, final Duration ttl, final LongSupplier nanos) {

        if (maxSize <= 0) {

            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }

        if (ttl.isZero() || ttl.isNegative()) {

            throw new IllegalArgumentException("ttl must be positive: " + ttl);
        }
        this.vectors = Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterWrite(ttl)
            .ticker(nanos::getAsLong)
            .executor(Runnable::run)
            .buildAsync();
    }

    /**
     * The normal form of a query: Unicode compatibility composed, trimmed, white space collapsed, lower case. Two
     * queries that differ only in spacing or case share one vector.
     *
     * @param  text the query as typed.
     * @return      the normal form.
     */
    public static String normalise(final String text) {

        return WHITESPACE.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC).strip())
            .replaceAll(" ")
            .toLowerCase(Locale.ROOT);
    }

    /**
     * The vector of a query, embedded once for as long as it is kept.
     *
     * @param  model  the embedding model.
     * @param  tenant the tenant the query is asked in, {@code null} when the request is bound to none.
     * @param  text   the normalised query text.
     * @param  loader embeds the text; subscribed only on a miss, and shared by concurrent callers of the tenant.
     * @return        the vector. Callers must not modify it.
     */
    public Mono<float[]> vector(
        final String model, final @Nullable String tenant, final String text, final Supplier<Mono<float[]>> loader) {

        return Mono.defer(() -> {

            final CompletableFuture<float[]> future
                = vectors.get(model + SEPARATOR + Objects.requireNonNullElse(tenant, "") + SEPARATOR + text,
                    (key, executor) -> loader.get().toFuture());
            return Mono.fromFuture(future, true);
        });
    }

    /**
     * How many vectors are kept right now.
     *
     * @return the number of entries.
     */
    public long size() {

        vectors.synchronous().cleanUp();
        return vectors.synchronous().estimatedSize();
    }
}
