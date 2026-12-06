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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedBodyHttpServletRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

/**
 * Spring MVC filter that wires HTTP {@code Idempotency-Key}
 * replay-prevention into every body-driven bulk request — mirrors
 * the Stripe / Adyen / AWS retry-safety model.
 *
 * <p>
 * On the inbound side the filter reads the {@code Idempotency-Key}
 * request header and, when present, queries the configured
 * {@link IdempotencyStore}; a cached entry is written back to
 * the response with its original status, body bytes, and a
 * {@code Cache-Control: no-store} header so intermediaries do not
 * re-serve the per-key response — and the filter chain is
 * short-circuited (the controller does not run).
 * </p>
 *
 * <p>
 * On the outbound side a {@link ContentCachingResponseWrapper}
 * captures the serialized response body; if the operation produced
 * a non-error status ({@code 2xx} or {@code 207}), the filter stores
 * the {@code {status, body}} pair under the same key so a subsequent
 * retry replays the original outcome instead of re-running the
 * operation. {@code 4xx} / {@code 5xx} responses are not cached:
 * client errors should not lock in a permanent failure, and server
 * errors are transient by definition.
 * </p>
 *
 * <p>
 * The filter itself only buffers the request body (hashing it), wraps
 * the response and, once the operation ran, stores the response. The
 * decision to replay is taken by the {@link BulkIdempotencyInterceptor}
 * in the dispatcher, after every servlet filter: the key a response is
 * stored under includes the caller, and the authenticated principal is
 * only reliably known there, whatever order the application registers
 * Spring Security's filter chain in. The key is the SHA-256 of caller,
 * method, request path and {@code Idempotency-Key}; the body hash is
 * stored with the response so the same key with a different body
 * answers {@code 422 Unprocessable Content}.
 * </p>
 *
 * <p>
 * The filter is scoped to the bulk sub-path
 * ({@code /…/${ultima-nexus.bulk.path-segment}}) so it never
 * inspects requests outside the bulk surface — the cost of looking
 * for an {@code Idempotency-Key} on every single request is wasted
 * work for the rest of the application.
 * </p>
 *
 * {@snippet :
 *
 * IdempotencyStore store = new CaffeineIdempotencyStore();
 *
 * BulkIdempotencyFilter filter = new BulkIdempotencyFilter(store, "/bulk");
 * }
 *
 * @author Malcolm Rozé
 * @see    IdempotencyStore
 * @see    CachedIdempotentResponse
 * @since  0.9.0
 */
public final class BulkIdempotencyFilter extends OncePerRequestFilter {

    /** The HTTP request header that carries the per-request idempotency key. */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** Lowest status that opts out of caching (client-error region begins). */
    private static final int FIRST_NON_CACHEABLE_STATUS = 400;

    /** Value of the {@code Cache-Control} header on cached / replayed responses. */
    private static final String CACHE_CONTROL_NO_STORE = "no-store";

    /** Hash algorithm of the derived store key and the body hash. */
    private static final String SHA_256 = "SHA-256";

    /** Hex encoder for digests. */
    private static final HexFormat HEX = HexFormat.of();

    /** The persistence store the filter consults and updates. */
    private final IdempotencyStore idempotencyStore;

    /** The URL path fragment marking a bulk request (e.g. {@code "/bulk"}). */
    private final String bulkPathSegment;

    /**
     * Creates a filter backed by the supplied store, scoped to the
     * configured bulk sub-path.
     *
     * @param idempotencyStore the persistence store (never
     *                         {@code null}).
     * @param bulkPathSegment  the bulk URL path fragment used to scope
     *                         the filter (never {@code null} or
     *                         blank).
     */
    @SuppressWarnings("PMD.CallSuperInConstructor")
    public BulkIdempotencyFilter(final IdempotencyStore idempotencyStore, final String bulkPathSegment) {

        this.idempotencyStore = Objects.requireNonNull(idempotencyStore, "idempotencyStore");
        Objects.requireNonNull(bulkPathSegment, "bulkPathSegment");

        if (bulkPathSegment.isBlank()) {

            throw new IllegalArgumentException("bulkPathSegment must not be blank");
        }
        this.bulkPathSegment = normaliseSegment(bulkPathSegment);
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {

        return !request.getRequestURI().toLowerCase(Locale.ROOT).contains(bulkPathSegment);
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        final String idempotencyKey = readIdempotencyKey(request);

        if (idempotencyKey == null) {

            filterChain.doFilter(request, response);
            return;
        }
        final byte[] requestBody = request.getInputStream().readAllBytes();
        final BulkIdempotencyState state = new BulkIdempotencyState(idempotencyKey, sha256Hex(requestBody));
        request.setAttribute(BulkIdempotencyState.ATTRIBUTE, state);
        final ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);

        try {

            filterChain.doFilter(new CachedBodyHttpServletRequest(request, requestBody), wrapper);
            captureSuccessfulResponse(state, wrapper);
        } finally {

            releaseHold(state);
        }
        wrapper.copyBodyToResponse();
    }

    // The interceptor took the key before the handler ran; whatever the handler did, the key is given back here.
    private void releaseHold(final BulkIdempotencyState state) {

        final String storeKey = state.getStoreKey();

        if (state.isHoldingKey() && storeKey != null) {

            idempotencyStore.release(storeKey);
        }
    }

    private static String normaliseSegment(final String segment) {

        final String prefixed;

        if (segment.startsWith("/")) {

            prefixed = segment;
        } else {

            prefixed = "/" + segment;
        }
        return prefixed.toLowerCase(Locale.ROOT);
    }

    @Nullable
    private static String readIdempotencyKey(final HttpServletRequest request) {

        final String raw = request.getHeader(IDEMPOTENCY_KEY_HEADER);

        if (raw == null || raw.isBlank()) {

            return null;
        }
        return raw.trim();
    }

    static String sha256Hex(final byte[] value) {

        try {

            return HEX.formatHex(MessageDigest.getInstance(SHA_256).digest(value));
        } catch (final NoSuchAlgorithmException ex) {

            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private
        void captureSuccessfulResponse(final BulkIdempotencyState state, final ContentCachingResponseWrapper wrapper) {

        final String storeKey = state.getStoreKey();

        if (storeKey == null || state.isReplayed() || wrapper.getStatus() >= FIRST_NON_CACHEABLE_STATUS) {

            return;
        }
        idempotencyStore.store(storeKey, new CachedIdempotentResponse(wrapper.getStatus(),
            wrapper.getContentAsByteArray(), MediaType.APPLICATION_JSON_VALUE, state.getBodyHash()));
        wrapper.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
    }
}
