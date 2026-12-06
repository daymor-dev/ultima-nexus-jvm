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
import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link IdempotencyWebFilter}: the replay of a repeated key, the refusal of a key reused with another
 * body, the isolation of callers, and what is and is not remembered.
 */
class IdempotencyWebFilterTest {

    /** The bulk route under test. */
    private static final String BULK = "/api/items/bulk";

    /** The key the clients send. */
    private static final String KEY = "key-1";

    /** The request body of the first attempt. */
    private static final String BODY = "{\"items\":[1]}";

    /** The first caller. */
    private static final String ALICE = "alice";

    /** The assertion message for a replayed second attempt. */
    private static final String SECOND_NOT_RUN = "the second attempt did not run";

    /** A request body that differs from the first. */
    private static final String OTHER_BODY = "{\"items\":[2]}";

    /** The body the handler answers on its second call. */
    private static final String SECOND_ANSWER = "answer-2";

    /** The body the handler answers on its first call. */
    private static final String FIRST_ANSWER = "answer-1";

    /** The value of {@code Cache-Control} on a stored response. */
    private static final String NO_STORE = "no-store";

    /** A route that is not a bulk route. */
    private static final String ITEMS_PATH = "/api/items";

    /** The number of distinct callers (and so runs) in the isolation test. */
    private static final int THREE = 3;

    /** The time to live of the filter's store. */
    private static final Duration TTL = Duration.ofMinutes(5);

    /** The entry bound of the filter's store. */
    private static final int MAX_ENTRIES = 100;

    /** The status a refused reuse answers. */
    private static final int UNPROCESSABLE = 422;

    @Test
    @DisplayName("Should run the handler and remember nothing when the request carries no key")
    void shouldPassThroughWhenNoKey() {

        final Handler handler = new Handler(HttpStatus.OK);
        final IdempotencyWebFilter filter = filter();

        run(filter, handler, request(BULK, BODY, null), null);
        run(filter, handler, request(BULK, BODY, null), null);

        assertThat(handler.calls).hasValue(2);
    }

    @Test
    @DisplayName("Should replay the stored status and body when the same key and body are sent again")
    void shouldReplayWhenSameKeyAndBody() {

        final Handler handler = new Handler(HttpStatus.MULTI_STATUS);
        final IdempotencyWebFilter filter = filter();

        final MockServerWebExchange first = run(filter, handler, request(BULK, BODY, KEY), ALICE);
        final MockServerWebExchange second = run(filter, handler, request(BULK, BODY, KEY), ALICE);

        assertThat(handler.calls).as(SECOND_NOT_RUN).hasValue(1);
        assertThat(second.getResponse().getStatusCode()).isEqualTo(HttpStatus.MULTI_STATUS);
        assertThat(text(second)).isEqualTo(text(first)).isEqualTo(FIRST_ANSWER);
        assertThat(second.getResponse().getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        assertThat(first.getResponse().getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
    }

    @Test
    @DisplayName("Should refuse with 422 and run nothing when the key is reused with a different body")
    void shouldRefuseWhenSameKeyAndDifferentBody() {

        final Handler handler = new Handler(HttpStatus.OK);
        final IdempotencyWebFilter filter = filter();

        run(filter, handler, request(BULK, BODY, KEY), ALICE);
        final MockServerWebExchange reused = run(filter, handler, request(BULK, OTHER_BODY, KEY), ALICE);

        assertThat(handler.calls).hasValue(1);
        assertThat(reused.getResponse().getStatusCode().value()).isEqualTo(UNPROCESSABLE);
        assertThat(text(reused)).contains("Idempotency key reused with a different request body")
            .contains("\"code\":\"" + InFlightKeys.KEY_REUSED_CODE + "\"");
    }

    @Test
    @DisplayName("Should never show one caller the response stored for another caller using the same key")
    void shouldKeepCallersApart() {

        final Handler handler = new Handler(HttpStatus.OK);
        final IdempotencyWebFilter filter = filter();

        final MockServerWebExchange alice = run(filter, handler, request(BULK, BODY, KEY), ALICE);
        final MockServerWebExchange bob = run(filter, handler, request(BULK, BODY, KEY), "bob");
        final MockServerWebExchange anonymous = run(filter, handler, request(BULK, BODY, KEY), null);
        final MockServerWebExchange aliceAgain = run(filter, handler, request(BULK, BODY, KEY), ALICE);

        assertThat(handler.calls).as("each caller ran once").hasValue(THREE);
        assertThat(text(alice)).isEqualTo(FIRST_ANSWER);
        assertThat(text(bob)).isEqualTo(SECOND_ANSWER);
        assertThat(text(anonymous)).isEqualTo("answer-3");
        assertThat(text(aliceAgain)).as("alice is replayed her own answer").isEqualTo(FIRST_ANSWER);
    }

    @Test
    @DisplayName("Should keep the same key apart per method and per path")
    void shouldKeepMethodsAndPathsApart() {

        final Handler handler = new Handler(HttpStatus.OK);
        final IdempotencyWebFilter filter = filter();

        run(filter, handler, request(BULK, BODY, KEY), ALICE);
        run(filter, handler, request("/api/other/bulk", BODY, KEY), ALICE);
        run(filter, handler, MockServerHttpRequest.put(BULK).header("Idempotency-Key", KEY).body(BODY), ALICE);

        assertThat(handler.calls).hasValue(THREE);
    }

    @Test
    @DisplayName("Should not remember a failed response, so the request can be retried")
    void shouldNotRememberFailure() {

        final Handler handler = new Handler(HttpStatus.BAD_REQUEST);
        final IdempotencyWebFilter filter = filter();

        run(filter, handler, request(BULK, BODY, KEY), ALICE);
        run(filter, handler, request(BULK, BODY, KEY), ALICE);

        assertThat(handler.calls).hasValue(2);
    }

    @Test
    @DisplayName("Should ignore a request that is not on the bulk route")
    void shouldIgnoreNonBulkRoute() {

        final Handler handler = new Handler(HttpStatus.OK);
        final IdempotencyWebFilter filter = filter();

        run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);
        run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);

        assertThat(handler.calls).hasValue(2);
    }

    @Test
    @DisplayName("Should replay a single write served by a marked handler when the same key and body are sent again")
    void shouldReplayMarkedSingleWrite() {

        final Handler handler = new Handler(HttpStatus.CREATED);
        final IdempotencyWebFilter filter = filterMarking(true);

        final MockServerWebExchange first = run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);
        final MockServerWebExchange second = run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);

        assertThat(handler.calls).as(SECOND_NOT_RUN).hasValue(1);
        assertThat(second.getResponse().getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(text(second)).isEqualTo(text(first)).isEqualTo(FIRST_ANSWER);
    }

    @Test
    @DisplayName("Should replay the Location and ETag the first response carried")
    void shouldReplayLocationAndEtag() {

        final Handler handler = new Handler(HttpStatus.CREATED);
        final IdempotencyWebFilter filter = filterMarking(true);

        run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);
        final MockServerWebExchange replayed = run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);

        assertThat(replayed.getResponse().getHeaders().getFirst(HttpHeaders.LOCATION)).isEqualTo("/api/items/1");
        assertThat(replayed.getResponse().getHeaders().getFirst(HttpHeaders.ETAG)).isEqualTo("\"v1\"");
    }

    @Test
    @DisplayName("Should refuse with 422 when a marked single write reuses a key with a different body")
    void shouldRefuseMarkedSingleWriteWhenKeyReusedWithDifferentBody() {

        final Handler handler = new Handler(HttpStatus.CREATED);
        final IdempotencyWebFilter filter = filterMarking(true);

        run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);
        final MockServerWebExchange reused = run(filter, handler, request(ITEMS_PATH, OTHER_BODY, KEY), ALICE);

        assertThat(handler.calls).hasValue(1);
        assertThat(reused.getResponse().getStatusCode().value()).isEqualTo(UNPROCESSABLE);
    }

    @Test
    @DisplayName("Should never replay a marked single write's response to another caller using the same key")
    void shouldKeepCallersApartOnMarkedSingleWrite() {

        final Handler handler = new Handler(HttpStatus.CREATED);
        final IdempotencyWebFilter filter = filterMarking(true);

        final MockServerWebExchange alice = run(filter, handler, request(ITEMS_PATH, BODY, KEY), ALICE);
        final MockServerWebExchange bob = run(filter, handler, request(ITEMS_PATH, BODY, KEY), "bob");

        assertThat(handler.calls).as("bob's request ran, it was not answered from alice's").hasValue(2);
        assertThat(text(alice)).isEqualTo(FIRST_ANSWER);
        assertThat(text(bob)).isEqualTo(SECOND_ANSWER);
    }

    @Test
    @DisplayName("Should hand the handler the same body it was sent")
    void shouldHandTheBodyOnToTheHandler() {

        final Handler handler = new Handler(HttpStatus.OK);

        run(filter(), handler, request(BULK, BODY, KEY), ALICE);

        assertThat(handler.lastBody).isEqualTo(BODY);
    }

    @Test
    @DisplayName("Should forget a response after the time to live and keep to the entry bound")
    void shouldBoundTheInMemoryStore() {

        final MutableClock clock = new MutableClock();
        final InMemoryReactiveIdempotencyStore store
            = new InMemoryReactiveIdempotencyStore(Duration.ofMinutes(1), 2, InFlightKeys.DEFAULT_TIMEOUT, clock);
        final CachedReactiveResponse response = new CachedReactiveResponse(200, new byte[] {
            1
        }, null, null, null, null);

        store.store("a", response).block();
        store.store("b", response).block();
        store.store("c", response).block();

        assertThat(store.lookup("a").block()).as("the oldest entry made room").isNull();
        assertThat(store.lookup("b").block()).isNotNull();
        assertThat(store.lookup("c").block()).isNotNull();

        clock.advance(Duration.ofMinutes(2));

        assertThat(store.lookup("b").block()).as("expired").isNull();
    }

    private static IdempotencyWebFilter filter() {

        return filterMarking(false);
    }

    private static IdempotencyWebFilter filterMarking(final boolean marked) {

        return new IdempotencyWebFilter(
            new InMemoryReactiveIdempotencyStore(TTL, MAX_ENTRIES, InFlightKeys.DEFAULT_TIMEOUT), "bulk",
            exchange -> Mono.just(marked));
    }

    private static MockServerHttpRequest request(final String path, final String body, final String key) {

        final MockServerHttpRequest.BodyBuilder builder = MockServerHttpRequest.post(path);

        if (key != null) {

            builder.header(IdempotencyWebFilter.IDEMPOTENCY_KEY_HEADER, key);
        }
        return builder.body(body);
    }

    private static MockServerWebExchange run(
        final IdempotencyWebFilter filter, final Handler handler, final MockServerHttpRequest request,
        final String caller) {

        final MockServerWebExchange.Builder builder = MockServerWebExchange.builder(request);

        if (caller != null) {

            final Principal principal = () -> caller;
            builder.principal(principal);
        }
        final MockServerWebExchange exchange = builder.build();
        filter.filter(exchange, handler).block();
        return exchange;
    }

    private static String text(final MockServerWebExchange exchange) {

        return exchange.getResponse().getBodyAsString().block();
    }

    /** The downstream handler: counts its calls and answers a body naming the call. */
    private static final class Handler implements WebFilterChain {

        /** The number of times the handler ran. */
        private final AtomicInteger calls = new AtomicInteger();

        /** The status it answers. */
        private final HttpStatus status;

        /** The body it last read. */
        private String lastBody;

        Handler(final HttpStatus status) {

            this.status = status;
        }

        @Override
        public Mono<Void> filter(final ServerWebExchange exchange) {

            final int call = calls.incrementAndGet();

            return exchange.getRequest().getBody().map(buffer -> {

                final byte[] bytes = new byte[buffer.readableByteCount()];
                buffer.read(bytes);
                return new String(bytes, StandardCharsets.UTF_8);
            }).defaultIfEmpty("").next().flatMap(body -> {

                lastBody = body;
                exchange.getResponse().setStatusCode(status);
                exchange.getResponse().getHeaders().set(HttpHeaders.LOCATION, "/api/items/" + call);
                exchange.getResponse().getHeaders().set(HttpHeaders.ETAG, "\"v" + call + "\"");
                final DataBuffer answer
                    = exchange.getResponse().bufferFactory().wrap(("answer-" + call).getBytes(StandardCharsets.UTF_8));

                return exchange.getResponse().writeWith(Mono.just(answer));
            });
        }
    }

    /** A clock the test moves by hand. */
    private static final class MutableClock extends Clock {

        /** The current instant. */
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(final Duration by) {

            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {

            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final ZoneId zone) {

            return this;
        }

        @Override
        public Instant instant() {

            return now;
        }
    }
}
