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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpRequestDecorator;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

/**
 * Makes a reactive write replay-safe: a repeated request carrying the same {@code Idempotency-Key} answers the
 * stored response instead of running again.
 *
 * <p>
 * The reactive peer of the blocking idempotency-key filters, with their contract for a key reused with a different
 * body. It applies to requests whose path contains the bulk path segment and to requests served by a handler marked
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.Idempotent} (the generated single writes of
 * an {@code @ApiMeta(idempotent = true)} entity). What is remembered is scoped to the caller: the stored response is
 * keyed by the authenticated name
 * (or an anonymous marker), the method, the path and the key, so two callers using the same key never see each
 * other's response. The hash of the request body is stored with the response:
 * </p>
 * <ul>
 * <li>same key and same body replays the stored status, body and content type, with {@code Cache-Control:
 * no-store};</li>
 * <li>same key and a different body answers {@code 422 Unprocessable Content}, nothing runs;</li>
 * <li>a response with a status of {@code 400} or above is not stored, so a failed request can be retried;</li>
 * <li>a duplicate that arrives while the first is still running is not held back: both run, as on the blocking
 * stack, and the later response replaces the earlier one.</li>
 * </ul>
 *
 * {@snippet :
 *
 * WebFilter filter = new IdempotencyWebFilter(store, "bulk", handlers);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveIdempotencyStore
 * @since  0.9.0
 */
public final class IdempotencyWebFilter implements WebFilter, Ordered {

    /** The request header carrying the key. */
    public static final String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** The first status that is not worth replaying. */
    private static final int FIRST_NON_CACHEABLE_STATUS = 400;

    /** The {@code Cache-Control} value of every response this filter touches. */
    private static final String CACHE_CONTROL_NO_STORE = "no-store";

    /** Seconds a refused duplicate is told to wait before it retries with the same key. */
    private static final String RETRY_AFTER_SECONDS = "1";

    /** The key component of a caller that is not authenticated. */
    private static final String ANONYMOUS = "anonymous";

    /** The prefix of the key component of an authenticated caller, so no name can collide with the marker. */
    private static final String USER_PREFIX = "user:";

    /** The body of the refusal of a key reused with a different body. */
    private static final String REUSED_BODY
        = "{\"type\":\"about:blank\",\"title\":\"Idempotency key reused with a different request body\","
            + "\"status\":422,\"code\":\""
            + InFlightKeys.KEY_REUSED_CODE
            + "\"}";

    /** The hex encoder of the body hash. */
    private static final HexFormat HEX = HexFormat.of();

    /** The store remembering the responses. */
    private final ReactiveIdempotencyStore store;

    /** The lower-cased bulk path segment, with its leading slash. */
    private final String bulkPathSegment;

    /** Tells whether the handler a request reaches is marked for replay. */
    private final IdempotentHandlers handlers;

    /**
     * Creates the filter.
     *
     * @param store           the store remembering the responses.
     * @param bulkPathSegment the bulk sub-path segment, such as {@code bulk}.
     * @param idempotent      tells whether the handler a request reaches is marked for replay.
     */
    public IdempotencyWebFilter(
        final ReactiveIdempotencyStore store, final String bulkPathSegment, final IdempotentHandlers idempotent) {

        this.store = Objects.requireNonNull(store, "store");
        this.handlers = Objects.requireNonNull(idempotent, "idempotent");
        Objects.requireNonNull(bulkPathSegment, "bulkPathSegment");

        if (bulkPathSegment.isBlank()) {

            throw new IllegalArgumentException("bulkPathSegment must not be blank");
        }
        this.bulkPathSegment = normalise(bulkPathSegment);
    }

    @Override
    public int getOrder() {

        // After the security filter chain, so the authenticated principal is known.
        return 0;
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        final String idempotencyKey = readKey(exchange.getRequest());

        if (idempotencyKey == null) {

            return chain.filter(exchange);
        }
        return appliesTo(exchange).flatMap(applies -> {

            if (applies) {

                return replaySafe(exchange, chain, idempotencyKey);
            }
            return chain.filter(exchange);
        });
    }

    private Mono<Void> replaySafe(
        final ServerWebExchange exchange, final WebFilterChain chain, final String idempotencyKey) {

        return exchange.getPrincipal()
            .map(principal -> USER_PREFIX + principal.getName())
            .defaultIfEmpty(ANONYMOUS)
            .flatMap(caller -> DataBufferUtils.join(exchange.getRequest().getBody())
                .map(IdempotencyWebFilter::bytesOf)
                .defaultIfEmpty(new byte[0])
                .flatMap(
                    body -> handle(exchange, chain, storeKey(caller, exchange.getRequest(), idempotencyKey), body)));
    }

    private Mono<Void> handle(
        final ServerWebExchange exchange, final WebFilterChain chain, final String storeKey, final byte[] body) {

        final String bodyHash = sha256Hex(body);

        return store.lookup(storeKey).map(Optional::of).defaultIfEmpty(Optional.empty()).flatMap(cached -> {

            if (cached.isPresent()) {

                return replay(exchange.getResponse(), cached.get(), bodyHash);
            }
            return guarded(exchange, chain, storeKey, body, bodyHash);
        });
    }

    // The first request of a key runs; a duplicate that arrives while it runs has nothing to replay yet and must not
    // run a second time, so it is refused instead (draft-ietf-httpapi-idempotency-key-header: 409 Conflict). The
    // claim is on the store, so with a shared store it holds across instances, and it is given back however the
    // request ends, a cancelled one included.
    private Mono<Void> guarded(
        final ServerWebExchange exchange, final WebFilterChain chain, final String storeKey, final byte[] body,
        final String bodyHash) {

        return store.claim(storeKey).flatMap(outcome -> {

            if (outcome != InFlightKeys.Outcome.ACQUIRED) {

                return refuse(exchange.getResponse(), outcome);
            }
            return store.lookup(storeKey).map(Optional::of).defaultIfEmpty(Optional.empty()).flatMap(finished -> {

                // The request that held the key may have finished between the first lookup and the claim.
                if (finished.isPresent()) {

                    return replay(exchange.getResponse(), finished.get(), bodyHash);
                }
                return execute(exchange, chain, storeKey, body, bodyHash);
            }).doFinally(signal -> store.release(storeKey).subscribe());
        });
    }

    private static Mono<Void> refuse(final ServerHttpResponse response, final InFlightKeys.Outcome outcome) {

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
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.getHeaders().set(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
        response.getHeaders().set(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        return write(response,
            ("{\"type\":\"about:blank\",\"title\":\""
                + title
                + "\",\"status\":"
                + status.value()
                + ",\"code\":\""
                + code
                + "\"}").getBytes(StandardCharsets.UTF_8));
    }

    private static Mono<Void> replay(
        final ServerHttpResponse response, final CachedReactiveResponse cached, final String incomingBodyHash) {

        final String storedHash = cached.requestBodyHash();
        response.getHeaders().set(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);

        if (storedHash != null && !storedHash.equals(incomingBodyHash)) {

            response.setStatusCode(HttpStatus.UNPROCESSABLE_CONTENT);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return write(response, REUSED_BODY.getBytes(StandardCharsets.UTF_8));
        }
        response.setStatusCode(HttpStatusCode.valueOf(cached.status()));

        if (cached.contentType() != null) {

            response.getHeaders().set(HttpHeaders.CONTENT_TYPE, cached.contentType());
        }

        if (cached.location() != null) {

            response.getHeaders().set(HttpHeaders.LOCATION, cached.location());
        }

        if (cached.etag() != null) {

            response.getHeaders().set(HttpHeaders.ETAG, cached.etag());
        }
        return write(response, cached.bodyBytes());
    }

    private Mono<Void> execute(
        final ServerWebExchange exchange, final WebFilterChain chain, final String storeKey, final byte[] body,
        final String bodyHash) {

        final AtomicReference<byte[]> written = new AtomicReference<>(new byte[0]);
        final CapturingResponse response = new CapturingResponse(exchange.getResponse(), written);
        exchange.getResponse().beforeCommit(() -> {

            if (response.statusValue() < FIRST_NON_CACHEABLE_STATUS) {

                response.getHeaders().set(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL_NO_STORE);
            }
            return Mono.empty();
        });
        final ServerHttpRequest request = new ServerHttpRequestDecorator(exchange.getRequest()) {

            @Override
            public Flux<DataBuffer> getBody() {

                return Flux.defer(() -> Flux.just(exchange.getResponse().bufferFactory().wrap(body)));
            }
        };

        return chain.filter(exchange.mutate().request(request).response(response).build())
            .then(Mono.defer(() -> remember(response, storeKey, written.get(), bodyHash)));
    }

    private Mono<Void> remember(
        final CapturingResponse response, final String storeKey, final byte[] responseBody, final String bodyHash) {

        if (response.statusValue() >= FIRST_NON_CACHEABLE_STATUS) {

            return Mono.empty();
        }
        return store.store(storeKey,
            new CachedReactiveResponse(response.statusValue(), responseBody,
                response.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE),
                response.getHeaders().getFirst(HttpHeaders.LOCATION), response.getHeaders().getFirst(HttpHeaders.ETAG),
                bodyHash));
    }

    private static Mono<Void> write(final ServerHttpResponse response, final byte[] body) {

        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    private Mono<Boolean> appliesTo(final ServerWebExchange exchange) {

        if (exchange.getRequest().getURI().getPath().toLowerCase(Locale.ROOT).contains(bulkPathSegment)) {

            return Mono.just(Boolean.TRUE);
        }
        return handlers.replayable(exchange);
    }

    private static String storeKey(final String caller, final ServerHttpRequest request, final String key) {

        return String.join("\n", caller, request.getMethod().name(), request.getURI().getPath(), key);
    }

    private static @Nullable String readKey(final ServerHttpRequest request) {

        final String raw = request.getHeaders().getFirst(IDEMPOTENCY_KEY_HEADER);

        if (raw == null || raw.isBlank()) {

            return null;
        }
        return raw.trim();
    }

    private static String normalise(final String segment) {

        final String prefixed;

        if (segment.startsWith("/")) {

            prefixed = segment;
        } else {

            prefixed = "/" + segment;
        }
        return prefixed.toLowerCase(Locale.ROOT);
    }

    private static byte[] bytesOf(final DataBuffer buffer) {

        final byte[] bytes = new byte[buffer.readableByteCount()];
        buffer.read(bytes);
        DataBufferUtils.release(buffer);
        return bytes;
    }

    private static String sha256Hex(final byte[] body) {

        try {

            return HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (final NoSuchAlgorithmException ex) {

            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    /** Copies the body a handler writes. */
    private static final class CapturingResponse extends ServerHttpResponseDecorator {

        /** Receives the body once it is written. */
        private final AtomicReference<byte[]> written;

        CapturingResponse(final ServerHttpResponse delegate, final AtomicReference<byte[]> written) {

            super(delegate);
            this.written = written;
        }

        int statusValue() {

            final HttpStatusCode status = getStatusCode();

            if (status == null) {

                return HttpStatus.OK.value();
            }
            return status.value();
        }

        @Override
        public Mono<Void> writeWith(final Publisher<? extends DataBuffer> body) {

            return DataBufferUtils.join(Flux.from(body))
                .map(IdempotencyWebFilter::bytesOf)
                .defaultIfEmpty(new byte[0])
                .flatMap(bytes -> {

                    written.set(bytes);
                    return super.writeWith(Mono.just(bufferFactory().wrap(bytes)));
                });
        }

        @Override
        public Mono<Void> writeAndFlushWith(final Publisher<? extends Publisher<? extends DataBuffer>> body) {

            return writeWith(Flux.from(body).concatMap(Flux::from));
        }
    }
}
