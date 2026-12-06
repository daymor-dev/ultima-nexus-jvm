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

import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;

/**
 * Conditional-request (RFC 7232) helpers for generated controllers
 * that need to emit {@code ETag} / {@code Last-Modified} response
 * headers and evaluate inbound {@code If-Match} /
 * {@code If-Unmodified-Since} preconditions.
 *
 * <p>
 * Two independent validators are supported in line with RFC 7232 §3,
 * each with a write-side and a read-side flavour:
 * </p>
 * <ul>
 * <li><strong>{@code ETag} + {@code If-Match} (write) /
 * {@code If-None-Match} (read)</strong> — strong validator built
 * from a JPA {@code @Version} counter (entities with
 * {@code versioned = true}). {@code If-Match} uses STRONG comparison
 * per RFC 7232 §3.1; {@code If-None-Match} uses WEAK comparison per
 * §3.2 (a strong tag matches a weak tag with the same opaque
 * value).</li>
 * <li><strong>{@code Last-Modified} + {@code If-Unmodified-Since}
 * (write) / {@code If-Modified-Since} (read)</strong> — weak
 * validator built from a Spring Data auditing timestamp (entities
 * with {@code auditable = true}). Truncated to second precision per
 * RFC 7232 §2.2.</li>
 * </ul>
 *
 * <p>
 * The write-side checks ({@link #ifMatchPasses} /
 * {@link #ifUnmodifiedSincePasses}) return {@code true} when the
 * request header is absent so unconditional writes pass through
 * unchanged. When a header is present and fails to match the
 * server-side value, the precondition returns {@code false} and the
 * caller is expected to emit {@code 412 Precondition Failed}.
 * Malformed write-side headers fail closed (return {@code false})
 * to prevent silent override of the client's intent.
 * </p>
 *
 * <p>
 * A write evaluates both headers together through {@link WritePreconditions#passes}, which orders them as RFC 9110
 * section 13.2.2 does.
 * </p>
 *
 * <p>
 * The read-side checks ({@link #ifNoneMatchPasses} /
 * {@link #ifModifiedSincePasses}) return {@code true} when the
 * resource is fresh (the cache is stale, send the body) and
 * {@code false} when the resource is unchanged (the cache is fresh,
 * send {@code 304 Not Modified}). They follow RFC 9110 §13.1.3:
 * absent headers pass through (treat as a normal {@code 200}
 * response); malformed read-side headers fail OPEN (return
 * {@code true}) so a typo in a cache header never silently caches a
 * stale body — the client sees the fresh content.
 * </p>
 *
 * <p>
 * Header values follow standard HTTP shapes:
 * </p>
 * <ul>
 * <li>{@code ETag}: {@code "&lt;value&gt;"} (always strong; this
 * helper does not emit the {@code W/} weak prefix because JPA
 * {@code @Version} guarantees byte-for-byte equality on
 * unchanged state).</li>
 * <li>{@code If-Match}: comma-separated list of strong tags, or
 * {@code *} as the special "any current representation"
 * wildcard (RFC 7232 §3.1).</li>
 * <li>{@code If-Unmodified-Since}: HTTP-date in RFC 1123 format —
 * we parse via {@link java.time.format.DateTimeFormatter#RFC_1123_DATE_TIME}.</li>
 * </ul>
 *
 * {@snippet :
 *
 * // Build a 200 response with both validators
 * ResponseEntity<Company> response
 *     = ConditionalRequestSupport.okWith(company, company.getVersion(), company.getLastModifiedAt());
 *
 * // Inside a PATCH handler
 * if (!ConditionalRequestSupport.ifMatchPasses(ifMatchHeader, loaded.getVersion())) {
 *
 *     return ResponseEntity.status(HttpStatus.PRECONDITION_FAILED).build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class ConditionalRequestSupport {

    /** RFC 7232 §3.1 / §3.2 wildcard ({@code If-Match: *} and {@code If-None-Match: *}). */
    private static final String WILDCARD = "*";

    /** RFC 7232 §2.3 weak-validator prefix ({@code W/"<value>"}). */
    private static final String WEAK_PREFIX = "W/";

    private ConditionalRequestSupport() {

        // Not instantiable
    }

    /**
     * Builds a strong ETag string from a version counter. Returns
     * {@code null} when the supplied version is itself {@code null}
     * — the caller should then omit the header rather than emit a
     * meaningless {@code "null"} value.
     *
     * @param  version the entity's optimistic-lock version, or
     *                 {@code null} when the entity is not yet
     *                 persisted or not versioned.
     * @return         the strong-ETag string ({@code "&lt;version&gt;"})
     *                 or {@code null} when {@code version} is
     *                 {@code null}.
     */
    @Nullable
    public static String etagOf(@Nullable final Long version) {

        if (version == null) {

            return null;
        }

        return "\"" + version + '"';
    }

    /**
     * Builds an OK response with an {@code ETag} header derived
     * from the supplied version. When {@code version} is
     * {@code null}, the header is omitted and a plain
     * {@link ResponseEntity#ok(Object)} is returned.
     *
     * @param  body    the response body.
     * @param  version the entity's optimistic-lock version, or
     *                 {@code null} to omit the header.
     * @param  <T>     the body type.
     * @return         the response entity.
     */
    public static <T> ResponseEntity<T> okWithEtag(final T body, @Nullable final Long version) {

        if (version == null) {

            return ResponseEntity.ok(body);
        }

        return ResponseEntity.ok().eTag(etagOf(version)).body(body);
    }

    /**
     * Builds an OK response with a {@code Last-Modified} header
     * derived from the supplied timestamp. The timestamp is
     * truncated to second precision per RFC 7232 §2.2. When
     * {@code lastModifiedAt} is {@code null}, the header is
     * omitted.
     *
     * @param  body           the response body.
     * @param  lastModifiedAt the entity's last-modified instant,
     *                        or {@code null} to omit the header.
     * @param  <T>            the body type.
     * @return                the response entity.
     */
    public static <T> ResponseEntity<T> okWithLastModified(final T body, @Nullable final Instant lastModifiedAt) {

        if (lastModifiedAt == null) {

            return ResponseEntity.ok(body);
        }

        return ResponseEntity.ok().lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS)).body(body);
    }

    /**
     * Builds an OK response with both {@code ETag} and
     * {@code Last-Modified} headers, omitting either when the
     * source value is {@code null}.
     *
     * @param  body           the response body.
     * @param  version        the entity's optimistic-lock version.
     * @param  lastModifiedAt the entity's last-modified instant.
     * @param  <T>            the body type.
     * @return                the response entity.
     */
    public static <T> ResponseEntity<T> okWith(
        final T body, @Nullable final Long version, @Nullable final Instant lastModifiedAt) {

        final ResponseEntity.BodyBuilder builder = ResponseEntity.ok();

        if (version != null) {

            builder.eTag(etagOf(version));
        }

        if (lastModifiedAt != null) {

            builder.lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS));
        }

        return builder.body(body);
    }

    /**
     * Evaluates an inbound {@code If-Match} header against the
     * server-side optimistic-lock version. Returns {@code true}
     * when the header is absent, when it equals the wildcard
     * {@code *} (and the entity exists), or when one of the
     * comma-separated tags matches the server-side version.
     * Returns {@code false} when the header is present and no tag
     * matches, when the header is malformed, or when the wildcard
     * is supplied for a non-existent entity (caller-provided
     * {@code currentVersion} is {@code null}).
     *
     * @param  ifMatchHeader  the raw {@code If-Match} header value,
     *                        or {@code null} when absent.
     * @param  currentVersion the server-side optimistic-lock version
     *                        for the entity, or {@code null} when the
     *                        entity does not exist.
     * @return                {@code true} when the precondition
     *                        passes (or the header is absent);
     *                        {@code false} when it fails.
     */
    public static boolean ifMatchPasses(@Nullable final String ifMatchHeader, @Nullable final Long currentVersion) {

        if (ifMatchHeader == null || ifMatchHeader.isBlank()) {

            return true;
        }

        final String trimmed = ifMatchHeader.trim();

        if (WILDCARD.equals(trimmed)) {

            return currentVersion != null;
        }

        return currentVersion != null && tagListContains(trimmed, etagOf(currentVersion));
    }

    /**
     * Reads the optimistic-lock version an {@code If-Match} header names, for a write that must be applied only
     * while the row still holds it.
     *
     * <p>
     * The header is absent, or the wildcard {@code *}, when the caller sets no version to check: the result is then
     * {@code null}. Otherwise the first tag of the list is the version the caller read, as {@link #etagOf} wrote it
     * ({@code "3"}). A tag that is not such a version names no row this service ever stored, so the precondition
     * cannot hold and the write is refused.
     * </p>
     *
     * {@snippet :
     *
     * Long expected = ConditionalRequestSupport.expectedVersion("\"3\"");
     * // expected == 3L
     * }
     *
     * @param  ifMatchHeader               the raw {@code If-Match} header value, or {@code null} when absent.
     * @return                             the version the caller read, or {@code null} when none is named.
     * @throws PreconditionFailedException when the header names a tag that is not a version.
     */
    public static @Nullable Long expectedVersion(@Nullable final String ifMatchHeader) {

        if (ifMatchHeader == null || ifMatchHeader.isBlank() || WILDCARD.equals(ifMatchHeader.trim())) {

            return null;
        }
        final String first = ifMatchHeader.split(",")[0].trim();

        try {

            return Long.valueOf(first.replace("\"", ""));
        } catch (final NumberFormatException malformedTag) {

            throw new PreconditionFailedException(
                "If-Match names '" + first + "', which is not a version of this resource", malformedTag);
        }
    }

    private static boolean tagListContains(final String headerValue, final String currentTag) {

        boolean match = false;

        for (final String candidate: headerValue.split(",")) {

            if (currentTag.equals(candidate.trim())) {

                match = true;
            }
        }

        return match;
    }

    /**
     * Evaluates an inbound {@code If-Unmodified-Since} header
     * against the server-side last-modified timestamp. Returns
     * {@code true} when the header is absent, when the
     * server-side timestamp is at-or-before the supplied bound, or
     * when the server-side timestamp is itself {@code null} (an
     * unauditable entity). Returns {@code false} when the
     * server-side timestamp is strictly after the supplied bound,
     * or when the header is malformed.
     *
     * <p>
     * Both timestamps are truncated to second precision before
     * comparison per RFC 7232 §2.2.
     * </p>
     *
     * @param  ifUnmodifiedSinceHeader the raw
     *                                 {@code If-Unmodified-Since}
     *                                 header value, or {@code null}
     *                                 when absent.
     * @param  currentLastModifiedAt   the server-side last-modified
     *                                 instant, or {@code null} when
     *                                 unknown.
     * @return                         {@code true} when the
     *                                 precondition passes (or the
     *                                 header is absent); {@code false}
     *                                 when it fails.
     */
    public static boolean ifUnmodifiedSincePasses(
        @Nullable final String ifUnmodifiedSinceHeader, @Nullable final Instant currentLastModifiedAt) {

        if (ifUnmodifiedSinceHeader == null || ifUnmodifiedSinceHeader.isBlank() || currentLastModifiedAt == null) {

            return true;
        }

        final Instant bound = parseHttpDate(ifUnmodifiedSinceHeader);

        return bound != null && !currentLastModifiedAt.truncatedTo(ChronoUnit.SECONDS).isAfter(bound);
    }

    @Nullable
    private static Instant parseHttpDate(final String httpDate) {

        try {

            return Instant.from(DateTimeFormatter.RFC_1123_DATE_TIME.parse(httpDate.trim()))
                .truncatedTo(ChronoUnit.SECONDS);
        } catch (final DateTimeParseException ignored) {

            return null;
        }
    }

    /**
     * Evaluates an inbound {@code If-None-Match} header against the
     * server-side optimistic-lock version. Returns {@code true} when
     * the precondition PASSES (the cache is stale, the caller should
     * send the body); returns {@code false} when it FAILS (the cache
     * is fresh, the caller should send {@code 304 Not Modified}).
     *
     * <p>
     * Per RFC 7232 §3.2, comparison uses the WEAK algorithm: a strong
     * tag {@code "5"} matches a weak tag {@code W/"5"} with the same
     * opaque value. The wildcard {@code *} matches any existing
     * representation (returns {@code false}, i.e. precondition fails,
     * when the entity exists).
     * </p>
     *
     * <p>
     * Absent or blank headers pass through ({@code true}). A
     * {@code null} server-side version (entity not yet persisted)
     * causes any non-absent header to pass — there is no resource to
     * not-match against. Malformed headers fail OPEN ({@code true})
     * per RFC 9110 §13.1.3 — a typo in a cache header should not
     * silently keep a stale body in the client's cache.
     * </p>
     *
     * @param  ifNoneMatchHeader the raw {@code If-None-Match} header
     *                           value, or {@code null} when absent.
     * @param  currentVersion    the server-side optimistic-lock
     *                           version, or {@code null} when the
     *                           entity does not exist.
     * @return                   {@code true} when the cache is stale
     *                           (send the body); {@code false} when
     *                           the cache is fresh (send 304).
     */
    public static
        boolean ifNoneMatchPasses(@Nullable final String ifNoneMatchHeader, @Nullable final Long currentVersion) {

        if (ifNoneMatchHeader == null || ifNoneMatchHeader.isBlank() || currentVersion == null) {

            return true;
        }

        final String trimmed = ifNoneMatchHeader.trim();

        return !WILDCARD.equals(trimmed) && !weakTagListContains(trimmed, etagOf(currentVersion));
    }

    private static boolean weakTagListContains(final String headerValue, final String currentTag) {

        boolean match = false;

        for (final String candidate: headerValue.split(",")) {

            if (currentTag.equals(stripWeakPrefix(candidate.trim()))) {

                match = true;
            }
        }

        return match;
    }

    private static String stripWeakPrefix(final String tag) {

        if (tag.startsWith(WEAK_PREFIX)) {

            return tag.substring(WEAK_PREFIX.length());
        }

        return tag;
    }

    /**
     * Evaluates an inbound {@code If-Modified-Since} header against
     * the server-side last-modified timestamp. Returns {@code true}
     * when the precondition PASSES (the resource is newer than the
     * bound, the caller should send the body); returns {@code false}
     * when it FAILS (the resource is unchanged, the caller should
     * send {@code 304 Not Modified}).
     *
     * <p>
     * Both timestamps are truncated to second precision before
     * comparison per RFC 7232 §2.2. Absent headers pass through
     * ({@code true}). A {@code null} server-side timestamp (an
     * unauditable entity) passes — without a server-side reference
     * point we cannot decide the resource is unchanged. Malformed
     * headers fail OPEN ({@code true}) per RFC 9110 §13.1.3.
     * </p>
     *
     * @param  ifModifiedSinceHeader the raw {@code If-Modified-Since}
     *                               header value, or {@code null}
     *                               when absent.
     * @param  currentLastModifiedAt the server-side last-modified
     *                               instant, or {@code null} when
     *                               unknown.
     * @return                       {@code true} when the resource is
     *                               newer than the bound (send the
     *                               body); {@code false} when it is
     *                               unchanged (send 304).
     */
    public static boolean ifModifiedSincePasses(
        @Nullable final String ifModifiedSinceHeader, @Nullable final Instant currentLastModifiedAt) {

        if (ifModifiedSinceHeader == null || ifModifiedSinceHeader.isBlank() || currentLastModifiedAt == null) {

            return true;
        }

        final Instant bound = parseHttpDate(ifModifiedSinceHeader);

        return bound == null || currentLastModifiedAt.truncatedTo(ChronoUnit.SECONDS).isAfter(bound);
    }

    /**
     * Builds a {@code 304 Not Modified} response with {@code ETag}
     * and {@code Last-Modified} headers but no body. Used by safe
     * read endpoints when the client's cached representation is
     * still fresh per {@link #ifNoneMatchPasses} or
     * {@link #ifModifiedSincePasses}.
     *
     * <p>
     * Either header is omitted when the corresponding source value
     * is {@code null}. RFC 9110 §15.4.5 mandates 304 responses MUST
     * NOT include a body.
     * </p>
     *
     * @param  version        the entity's optimistic-lock version,
     *                        or {@code null} to omit the
     *                        {@code ETag} header.
     * @param  lastModifiedAt the entity's last-modified instant, or
     *                        {@code null} to omit the
     *                        {@code Last-Modified} header.
     * @return                the 304 response, with no body.
     */
    public static
        ResponseEntity<Void> notModified(@Nullable final Long version, @Nullable final Instant lastModifiedAt) {

        final ResponseEntity.HeadersBuilder<?> builder = ResponseEntity.status(HttpStatus.NOT_MODIFIED);

        if (version != null) {

            builder.eTag(etagOf(version));
        }

        if (lastModifiedAt != null) {

            builder.lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS));
        }

        return builder.build();
    }

    /**
     * Builds an OK response with {@code ETag}, {@code Last-Modified},
     * and {@code Cache-Control: no-store} headers. Used by mutating
     * endpoints (PUT / PATCH / DELETE response paths) so
     * intermediaries (proxies, CDNs) do not cache the mutation reply.
     *
     * <p>
     * The {@code no-store} directive forbids caching at every layer
     * but does not prevent the originating client from reading the
     * response body normally. Either of {@code version} /
     * {@code lastModifiedAt} may be {@code null}, in which case the
     * corresponding header is omitted.
     * </p>
     *
     * @param  body           the response body.
     * @param  version        the entity's optimistic-lock version.
     * @param  lastModifiedAt the entity's last-modified instant.
     * @param  <T>            the body type.
     * @return                the response entity.
     */
    public static <T> ResponseEntity<T> okWithNoStore(
        final T body, @Nullable final Long version, @Nullable final Instant lastModifiedAt) {

        final ResponseEntity.BodyBuilder builder = ResponseEntity.ok().cacheControl(CacheControl.noStore());

        if (version != null) {

            builder.eTag(etagOf(version));
        }

        if (lastModifiedAt != null) {

            builder.lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS));
        }

        return builder.body(body);
    }

    /**
     * Builds a {@code 201 Created} response with a {@code Location}
     * header and the resource's {@code ETag} / {@code Last-Modified}
     * validators, omitting either when its source value is
     * {@code null}. Used by create endpoints whose response body is a
     * representation that omits the version / audit columns, so the
     * validators are supplied from the freshness snapshot captured at
     * the persistence boundary rather than read off the body.
     *
     * @param  location       the {@code Location} URI of the created
     *                        resource.
     * @param  body           the response body.
     * @param  version        the entity's optimistic-lock version.
     * @param  lastModifiedAt the entity's last-modified instant.
     * @param  <T>            the body type.
     * @return                the response entity.
     */
    public static <T> ResponseEntity<T> createdWith(
        final URI location, final T body, @Nullable final Long version, @Nullable final Instant lastModifiedAt) {

        final ResponseEntity.BodyBuilder builder = ResponseEntity.created(location);

        if (version != null) {

            builder.eTag(etagOf(version));
        }

        if (lastModifiedAt != null) {

            builder.lastModified(lastModifiedAt.truncatedTo(ChronoUnit.SECONDS));
        }

        return builder.body(body);
    }
}
