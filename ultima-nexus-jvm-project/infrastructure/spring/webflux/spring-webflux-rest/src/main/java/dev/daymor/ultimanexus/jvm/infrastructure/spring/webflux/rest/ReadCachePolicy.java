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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.time.Duration;
import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.CacheControlSupport;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.ConditionalRequestSupport;

/**
 * The HTTP {@code Cache-Control} a reactive read controller puts on its single-row, page and count replies.
 *
 * <p>
 * It is what {@code @Cached(httpCacheControl = ...)} compiles to on the reactive stack. The stack has no
 * service-tier cache (a reactive service returns a publisher, not a value), so the response header is the whole
 * of the entity's caching, and it is the same header the blocking controller emits: a positive
 * {@code max-age} with {@code public} or {@code private}, {@code Vary: Accept}, or {@code no-store}.
 * </p>
 *
 * <p>
 * The validators ({@code ETag}, {@code Last-Modified}) always travel with the directive, so a cache that holds a
 * stale reply revalidates with {@code If-None-Match} or {@code If-Modified-Since} and WebFlux answers
 * {@code 304 Not Modified} without the body, on the precedence RFC 9110 section 13.2.2 fixes. A controller that
 * declares no policy emits no directive and behaves exactly as before.
 * </p>
 *
 * <p>
 * The scope is chosen at build time and is never widened here: an entity whose rows belong to a caller
 * ({@code @OwnedBy}) or that is secured is compiled to {@link #privateTo}, because a shared cache would otherwise
 * serve one caller's rows to the next.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public ReadCachePolicy readCachePolicy() {
 *
 *     return ReadCachePolicy.privateTo(600L);
 * }
 * }
 *
 * @param  kind          which header shape the policy emits.
 * @param  maxAgeSeconds the {@code max-age} of a positive policy; {@code 0} for the others.
 * @author               Malcolm Rozé
 * @see                  CacheControlSupport
 * @since                0.9.0
 */
public record ReadCachePolicy(Kind kind, long maxAgeSeconds) {

    /** The shared policy that emits no directive. */
    private static final ReadCachePolicy NONE = new ReadCachePolicy(Kind.NONE, 0L);

    /** The shared policy that forbids storing. */
    private static final ReadCachePolicy NO_STORE = new ReadCachePolicy(Kind.NO_STORE, 0L);

    /**
     * The header shape a policy emits.
     */
    public enum Kind {

        /** No directive; the reply carries only its validators. */
        NONE,

        /** {@code max-age} with {@code public}: a shared cache may store the reply. */
        SHARED,

        /** {@code max-age} with {@code private}: only the caller's own cache may store the reply. */
        PRIVATE,

        /** {@code no-store}: no cache may keep the reply. */
        NO_STORE
    }

    /**
     * Rejects a negative {@code max-age}, which no cache can interpret.
     *
     * @param  kind                     which header shape the policy emits.
     * @param  maxAgeSeconds            the {@code max-age} in seconds.
     * @throws IllegalArgumentException when {@code maxAgeSeconds} is negative.
     */
    public ReadCachePolicy {

        if (Duration.ofSeconds(maxAgeSeconds).isNegative()) {

            throw new IllegalArgumentException("max-age must not be negative: " + maxAgeSeconds);
        }
    }

    /**
     * Returns the policy that emits no {@code Cache-Control}.
     *
     * @return the shared no-directive policy.
     */
    public static ReadCachePolicy none() {

        return NONE;
    }

    /**
     * Returns the policy that forbids every cache from storing the reply.
     *
     * @return the shared {@code no-store} policy.
     */
    public static ReadCachePolicy noStore() {

        return NO_STORE;
    }

    /**
     * Returns the policy a shared cache (CDN, reverse proxy) may serve to any caller.
     *
     * @param  maxAgeSeconds the freshness lifetime in seconds.
     * @return               a {@code public, max-age=N} policy.
     */
    public static ReadCachePolicy shared(final long maxAgeSeconds) {

        return new ReadCachePolicy(Kind.SHARED, maxAgeSeconds);
    }

    /**
     * Returns the policy only the caller's own cache may serve.
     *
     * @param  maxAgeSeconds the freshness lifetime in seconds.
     * @return               a {@code private, max-age=N} policy.
     */
    public static ReadCachePolicy privateTo(final long maxAgeSeconds) {

        return new ReadCachePolicy(Kind.PRIVATE, maxAgeSeconds);
    }

    /**
     * Builds the {@code 200 OK} reply carrying the body, its validators and this policy's directive.
     *
     * @param  body           the response body.
     * @param  version        the row version for the {@code ETag}, or {@code null} for none.
     * @param  lastModifiedAt the row's last-modification instant, or {@code null} for none.
     * @param  <T>            the body type.
     * @return                the reply.
     */
    public <
        T> ResponseEntity<T> ok(final T body, @Nullable final Long version, @Nullable final Instant lastModifiedAt) {

        return switch (kind) {

            case NONE -> ConditionalRequestSupport.okWith(body, version, lastModifiedAt);
            case NO_STORE -> ConditionalRequestSupport.okWithNoStore(body, version, lastModifiedAt);
            case SHARED -> CacheControlSupport.okWithCache(body, version, lastModifiedAt, maxAgeSeconds,
                CacheControlSupport.CacheScope.PUBLIC);
            case PRIVATE -> CacheControlSupport.okWithCache(body, version, lastModifiedAt, maxAgeSeconds,
                CacheControlSupport.CacheScope.PRIVATE);
        };
    }
}
