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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ContentCachingResponseWrapper;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Spring MVC {@link OncePerRequestFilter} that implements the
 * {@code draft-ietf-httpapi-idempotency-key-header-08} runtime
 * contract for endpoints carrying {@link Idempotent}.
 *
 * <p>
 * On the inbound side the filter resolves the handler for the
 * incoming request; if the handler is a {@link HandlerMethod}
 * carrying {@link Idempotent} (either method-level or
 * class-level) AND the request has a non-blank
 * {@code Idempotency-Key} header, the filter buffers the request
 * body, computes a SHA-256 digest, and consults the configured
 * {@link IdempotencyStore}. Three outcomes:
 * </p>
 * <ol>
 * <li><b>Cache miss</b> — the filter forwards the request to the
 * handler, captures the outbound response, and stores it under the
 * key when the response is non-error (status {@code <400}).</li>
 * <li><b>Cache hit, same body hash</b> — the filter short-circuits
 * the request and replays the original response verbatim, adding a
 * {@code Cache-Control: no-store} header.</li>
 * <li><b>Cache hit, different body hash</b> — the filter rejects
 * with {@code 422 Unprocessable Entity} per the draft (the same
 * key must not be reused with a different intent).</li>
 * </ol>
 *
 * <p>
 * The stored response is scoped to the authenticated caller, the method, the path and the key (stored under their
 * SHA-256 digest), so two callers who happen to send the same key never see each other's response and a key reused
 * on another route is a new key.
 * </p>
 *
 * <p>
 * A duplicate that arrives while the first request of its key is still running has no stored response to replay
 * yet, so it is refused with {@code 409 Conflict} and a {@code Retry-After} header (as the draft asks of a retry sent
 * before the original completes) rather than run a second time. The claim is made on the {@link IdempotencyStore},
 * so with a shared (Redis or database) store it holds across instances; it lapses after the store's claim timeout, so
 * a request that died cannot block its key for ever.
 * </p>
 *
 * <p>
 * Requests without an {@code Idempotency-Key} header pass through
 * untouched (the header is opt-in for clients that want retry
 * safety). Requests whose handler does not carry {@link Idempotent}
 * also pass through unchanged so the filter has zero cost on
 * non-write paths.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyStore
 * @see    Idempotent
 * @since  0.9.0
 */
public final class IdempotencyKeyFilter extends OncePerRequestFilter {

    /** Public IETF-draft header name. */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** Lowest status that opts a response OUT of caching (errors are not idempotent). */
    private static final int FIRST_NON_CACHEABLE_STATUS = 400;

    /** {@code Cache-Control} value applied to cached and replayed responses. */
    private static final String CACHE_CONTROL_NO_STORE = "no-store";

    /** Hex-format renderer for SHA-256 digests. */
    private static final HexFormat HEX = HexFormat.of();

    /** Seconds a refused duplicate is told to wait before it retries with the same key. */
    private static final String RETRY_AFTER_SECONDS = "1";

    /** The caller name of a request nobody signed in for. */
    private static final String ANONYMOUS = "anonymous";

    /** Prefix of a signed-in caller's name, so no user can be named {@code anonymous}. */
    private static final String USER_PREFIX = "user:";

    /** SHA-256 algorithm name. */
    private static final String SHA_256 = "SHA-256";

    /** Handler mappings consulted to resolve the inbound request's handler. */
    private final List<HandlerMapping> handlerMappings;

    /** The persistence backing store. */
    private final IdempotencyStore store;

    /**
     * Creates the filter wired against the supplied handler
     * mappings (used to resolve the inbound request's handler
     * method) and the configured store.
     *
     * @param handlerMappings the Spring MVC handler mappings in
     *                        the application context.
     * @param store           the idempotency store.
     */
    @SuppressWarnings("PMD.CallSuperInConstructor")
    public IdempotencyKeyFilter(final List<HandlerMapping> handlerMappings, final IdempotencyStore store) {

        this.handlerMappings = List.copyOf(Objects.requireNonNull(handlerMappings, "handlerMappings"));
        this.store = Objects.requireNonNull(store, "store");
    }

    @Override
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain)
        throws ServletException, IOException {

        final String clientKey = readIdempotencyKey(request);

        if (clientKey == null || !resolvesToIdempotentHandler(request)) {

            filterChain.doFilter(request, response);
            return;
        }
        final byte[] bodyBytes;

        try {

            bodyBytes = request.getInputStream().readAllBytes();
        } catch (final IOException ex) {

            response.sendError(HttpStatus.BAD_REQUEST.value(), "Malformed request body");
            return;
        }
        final CachedBodyHttpServletRequest replayableRequest = new CachedBodyHttpServletRequest(request, bodyBytes);
        final String bodyHash = sha256Hex(bodyBytes);
        final String idempotencyKey = storeKey(request, clientKey);
        final Optional<CachedIdempotentResponse> cached = store.lookup(idempotencyKey);

        if (cached.isPresent()) {

            handleCacheHit(response, cached.get(), bodyHash);
            return;
        }
        runGuarded(replayableRequest, response, filterChain, idempotencyKey, bodyHash);
    }

    // The first request of a key runs; a duplicate that arrives while it runs has nothing to replay yet and must not
    // run a second time, so it is refused instead (draft-ietf-httpapi-idempotency-key-header: 409 Conflict).
    private void runGuarded(
        final HttpServletRequest replayableRequest, final HttpServletResponse response, final FilterChain filterChain,
        final String idempotencyKey, final String bodyHash)
        throws ServletException, IOException {

        final InFlightKeys.Outcome outcome = store.claim(idempotencyKey);

        if (outcome != InFlightKeys.Outcome.ACQUIRED) {

            refuse(response, outcome);
            return;
        }

        try {

            // The request that held the key may have finished between the first lookup and the acquire.
            final Optional<CachedIdempotentResponse> finished = store.lookup(idempotencyKey);

            if (finished.isPresent()) {

                handleCacheHit(response, finished.get(), bodyHash);
                return;
            }
            executeAndCapture(replayableRequest, response, filterChain, idempotencyKey, bodyHash);
        } finally {

            store.release(idempotencyKey);
        }
    }

    private static void refuse(final HttpServletResponse response, final InFlightKeys.Outcome outcome)
        throws IOException {

        final HttpStatus status;
        final String title;
        final String code;

        if (outcome == InFlightKeys.Outcome.DUPLICATE) {

            status = HttpStatus.CONFLICT;
            title = "A request is outstanding for this Idempotency-Key";
            code = InFlightKeys.IN_FLIGHT_CODE;
        } else {

            status = HttpStatus.SERVICE_UNAVAILABLE;
            title = "Too many Idempotency-Key requests are running";
            code = InFlightKeys.SATURATED_CODE;
        }
        response.reset();
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
        response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        response.getWriter()
            .write("{\"type\":\"about:blank\",\"title\":\""
                + title
                + "\",\"status\":"
                + status.value()
                + ",\"code\":\""
                + code
                + "\"}");
        response.flushBuffer();
    }

    @SuppressFBWarnings(
        value = "REC_CATCH_EXCEPTION",
        justification = "HandlerMapping.getHandler declares throws Exception per Spring's public contract; a "
            + "broken mapping must not break the request.")
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private boolean resolvesToIdempotentHandler(final HttpServletRequest request) {

        for (final HandlerMapping mapping: handlerMappings) {

            try {

                final HandlerExecutionChain chain = mapping.getHandler(request);

                if (chain != null
                    && chain.getHandler() instanceof final HandlerMethod handlerMethod
                    && isIdempotent(handlerMethod)) {

                    return true;
                }
            } catch (final Exception ignored) {

                // HandlerMapping.getHandler declares throws Exception; mapping resolution must not break the request.
                continue;
            }
        }
        return false;
    }

    private static boolean isIdempotent(final HandlerMethod handlerMethod) {

        final Method method = handlerMethod.getMethod();
        return method.isAnnotationPresent(Idempotent.class)
            || handlerMethod.getBeanType().isAnnotationPresent(Idempotent.class);
    }

    private static @Nullable String readIdempotencyKey(final HttpServletRequest request) {

        final String raw = request.getHeader(IDEMPOTENCY_KEY_HEADER);

        if (raw == null || raw.isBlank()) {

            return null;
        }
        return raw.trim();
    }

    private static void handleCacheHit(
        final HttpServletResponse response, final CachedIdempotentResponse cached, final String incomingBodyHash)
        throws IOException {

        final String storedHash = cached.requestBodyHash();

        if (storedHash != null && !storedHash.equals(incomingBodyHash)) {

            response.reset();
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
            response.getWriter()
                .write("{\"type\":\"about:blank\",\"title\":\"Idempotency key reused with a different request body\","
                    + "\"status\":422,\"code\":\""
                    + InFlightKeys.KEY_REUSED_CODE
                    + "\"}");
            response.flushBuffer();
            return;
        }
        writeCached(response, cached);
    }

    private void executeAndCapture(
        final HttpServletRequest replayableRequest, final HttpServletResponse response, final FilterChain filterChain,
        final String idempotencyKey, final String bodyHash)
        throws ServletException, IOException {

        final ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
        filterChain.doFilter(replayableRequest, responseWrapper);

        if (responseWrapper.getStatus() < FIRST_NON_CACHEABLE_STATUS) {

            final byte[] body = responseWrapper.getContentAsByteArray();
            store.store(idempotencyKey, new CachedIdempotentResponse(responseWrapper.getStatus(), body,
                responseWrapper.getContentType(), bodyHash));
            responseWrapper.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
        }
        responseWrapper.copyBodyToResponse();
    }

    private static void writeCached(final HttpServletResponse response, final CachedIdempotentResponse cached)
        throws IOException {

        response.reset();
        response.setStatus(cached.status());
        final String contentType = cached.contentType();

        if (contentType != null) {

            response.setContentType(contentType);
        }
        response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
        response.setContentLength(cached.bodyBytes().length);
        response.getOutputStream().write(cached.bodyBytes());
        response.flushBuffer();
    }

    // The client chooses the key, so alone it would let one caller read the response stored for another who used
    // the same string. The caller, the method and the path scope it, and the digest keeps the stored key a fixed 64
    // characters (the store holds no caller name, and a long header cannot overflow a key column).
    private static String storeKey(final HttpServletRequest request, final String clientKey) {

        final Principal principal = request.getUserPrincipal();
        final String caller;

        if (principal == null) {

            caller = ANONYMOUS;
        } else {

            caller = USER_PREFIX + principal.getName();
        }
        return sha256Hex(String.join("\n", caller, request.getMethod(), request.getRequestURI(), clientKey)
            .getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(final byte[] body) {

        try {

            final MessageDigest digest = MessageDigest.getInstance(SHA_256);
            return HEX.formatHex(digest.digest(body));
        } catch (final NoSuchAlgorithmException ex) {

            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
