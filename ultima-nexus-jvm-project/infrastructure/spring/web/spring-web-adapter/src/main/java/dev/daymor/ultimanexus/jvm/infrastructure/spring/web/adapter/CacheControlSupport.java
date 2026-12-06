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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;

/**
 * Read-path {@code Cache-Control} helpers used by generated
 * controllers when the source entity carries {@code @Cached}.
 *
 * <p>
 * Sibling of {@link ConditionalRequestSupport} keeping the
 * cache-emission responsibility separate so the conditional
 * (RFC 7232) helper class stays under the framework's PMD
 * coupling / method-count thresholds. Three helpers:
 * </p>
 * <ul>
 * <li>{@link #okWithCacheControl} — positive
 * {@code public,max-age=<n>} or {@code private,max-age=<n>} on a
 * plain {@code ResponseEntity.ok} body, no freshness validators.</li>
 * <li>{@link #okReadNoStore} — {@code no-store} on a read response
 * (used when the entity opts into
 * {@code @Cached(httpCacheControl = NO_STORE)}; mutation replies
 * use {@link ConditionalRequestSupport#okWithNoStore} which also
 * carries the {@code ETag} / {@code Last-Modified} validators).</li>
 * <li>{@link #okWithCache} — combines positive {@code Cache-Control}
 * with the {@code ETag} / {@code Last-Modified} validators so
 * upstream caches both expire by {@code max-age} AND can
 * revalidate without a body re-download.</li>
 * </ul>
 *
 * <p>
 * The application-level policy decision sits in the code generator
 * ({@code CacheControlSpec.resolve(...)}); this class is the runtime
 * receiver of the emitted helper invocations.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ConditionalRequestSupport
 * @since  0.9.0
 */
public final class CacheControlSupport {

    /**
     * {@code Vary} header value declaring that the cached representation is content-negotiated on the request's
     * {@code Accept} header — shared caches MUST key on {@code Accept} (RFC 9110 §12.5.5) so a client asking for
     * {@code application/json} is never served a cached {@code application/vnd.api+json} body or vice versa.
     */
    private static final String VARY_ACCEPT = HttpHeaders.ACCEPT;

    private CacheControlSupport() {

        // Not instantiable
    }

    /**
     * Scope directive for {@link #okWithCacheControl} and
     * {@link #okWithCache}.
     */
    public enum CacheScope {

        /** Public scope — shared intermediaries (CDNs, reverse proxies) may store the reply. */
        PUBLIC,

        /** Private scope — only the originating client may store the reply. */
        PRIVATE
    }

    /**
     * Builds an OK response with a positive {@code Cache-Control}
     * header derived from {@code maxAgeSeconds} and {@code scope}.
     * No freshness validators are set; combine with
     * {@link #okWithCache} when both {@code Cache-Control} and
     * {@code ETag} / {@code Last-Modified} are needed.
     *
     * @param  body          the response body.
     * @param  maxAgeSeconds the {@code max-age} directive value in
     *                       seconds.
     * @param  scope         the scope directive.
     * @param  <T>           the body type.
     * @return               the response entity.
     */
    public static <
        T> ResponseEntity<T> okWithCacheControl(final T body, final long maxAgeSeconds, final CacheScope scope) {

        return ResponseEntity.ok()
            .cacheControl(buildCacheControl(maxAgeSeconds, scope))
            .header(HttpHeaders.VARY, VARY_ACCEPT)
            .body(body);
    }

    /**
     * Builds an OK response with {@code Cache-Control: no-store} on
     * a read path. Used by generated read endpoints when the entity
     * carries {@code @Cached(httpCacheControl = NO_STORE)} so the
     * application's L3 cache hits without HTTP-layer caching at any
     * intermediate hop.
     *
     * @param  body the response body.
     * @param  <T>  the body type.
     * @return      the response entity.
     */
    public static <T> ResponseEntity<T> okReadNoStore(final T body) {

        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    /**
     * Builds an OK response with {@code ETag},
     * {@code Last-Modified}, and a positive {@code Cache-Control}
     * header. Used by generated read endpoints when the entity is
     * both versioned/auditable AND carries {@code @Cached} — gives
     * upstream caches both the freshness validator (so they can
     * revalidate via {@code If-None-Match} /
     * {@code If-Modified-Since}) and the {@code max-age} hint (so
     * they can serve from local storage until expiry without
     * revalidating).
     *
     * @param  body           the response body.
     * @param  version        the entity's optimistic-lock version,
     *                        or {@code null} to omit the {@code ETag}
     *                        header.
     * @param  lastModifiedAt the entity's last-modified instant, or
     *                        {@code null} to omit the
     *                        {@code Last-Modified} header.
     * @param  maxAgeSeconds  the {@code max-age} directive value in
     *                        seconds.
     * @param  scope          the scope directive.
     * @param  <T>            the body type.
     * @return                the response entity.
     */
    public static <T> ResponseEntity<T> okWithCache(
        final T body, @Nullable final Long version, @Nullable final Instant lastModifiedAt, final long maxAgeSeconds,
        final CacheScope scope) {

        final ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
            .cacheControl(buildCacheControl(maxAgeSeconds, scope))
            .header(HttpHeaders.VARY, VARY_ACCEPT);

        if (version != null) {

            builder.eTag(ConditionalRequestSupport.etagOf(version));
        }

        if (lastModifiedAt != null) {

            builder.lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS));
        }

        return builder.body(body);
    }

    private static CacheControl buildCacheControl(final long maxAgeSeconds, final CacheScope scope) {

        final CacheControl base = CacheControl.maxAge(Duration.ofSeconds(maxAgeSeconds));

        if (scope == CacheScope.PUBLIC) {

            return base.cachePublic();
        }
        return base.cachePrivate();
    }
}
