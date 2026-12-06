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
import java.time.Duration;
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
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the in-flight guard of {@link IdempotencyWebFilter}: a duplicate that arrives while the first request of a key
 * still runs is refused with {@code 409} and runs nothing, another caller is not held back, and a request that ends
 * without finishing (cancelled) gives its key back.
 */
class IdempotencyWebFilterInFlightTest {

    /** The route under test. */
    private static final String PATH = "/api/items";

    /** The key the clients send. */
    private static final String KEY = "key-1";

    /** The request body. */
    private static final String BODY = "{\"name\":\"a\"}";

    /** The first caller. */
    private static final String ALICE = "alice";

    /** The body the first run answers. */
    private static final String FIRST_ANSWER = "answer-1";

    /** The entry bound of the stores. */
    private static final int MAX_ENTRIES = 100;

    /** The time to live of the store. */
    private static final Duration TTL = Duration.ofMinutes(5);

    /** How long a test lets the released first request finish. */
    private static final Duration SETTLE = Duration.ofMillis(200);

    @Test
    @DisplayName("Should answer 409 and run nothing when the same caller repeats a key whose first request still runs")
    void shouldRefuseDuplicateWhileFirstRequestIsRunning() {

        final Sinks.Empty<Void> release = Sinks.empty();
        final Handler slow = new Handler(release.asMono());
        final IdempotencyWebFilter filter = filter();
        final Disposable first = filter.filter(exchange(ALICE), slow).subscribe();

        try {

            final MockServerWebExchange duplicate = exchange(ALICE);
            filter.filter(duplicate, new Handler(null)).block();

            assertThat(duplicate.getResponse().getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(duplicate.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotNull();
            assertThat(duplicate.getResponse().getBodyAsString().block()).contains("outstanding")
                .contains("\"code\":\"" + InFlightKeys.IN_FLIGHT_CODE + "\"");
            release.tryEmitEmpty();
            Mono.delay(SETTLE).block();
            assertThat(slow.calls).as("exactly one request ran").hasValue(1);

            final Handler after = new Handler(null);
            final MockServerWebExchange replayed = exchange(ALICE);
            filter.filter(replayed, after).block();
            assertThat(replayed.getResponse().getBodyAsString().block()).as("once finished the key replays")
                .isEqualTo(FIRST_ANSWER);
            assertThat(after.calls).hasValue(0);
        } finally {

            release.tryEmitEmpty();
            first.dispose();
        }
    }

    @Test
    @DisplayName("Should not hold back another caller's request with the same key while the first runs")
    void shouldNotCollideAcrossCallersWhileFirstRequestIsRunning() {

        final Sinks.Empty<Void> release = Sinks.empty();
        final IdempotencyWebFilter filter = filter();
        final Disposable first = filter.filter(exchange(ALICE), new Handler(release.asMono())).subscribe();

        try {

            final Handler bobs = new Handler(null);
            final MockServerWebExchange bob = exchange("bob");
            filter.filter(bob, bobs).block();

            assertThat(bob.getResponse().getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(bobs.calls).hasValue(1);
        } finally {

            release.tryEmitEmpty();
            first.dispose();
        }
    }

    @Test
    @DisplayName("Should release the key when the first request is cancelled, so a retry can run")
    void shouldReleaseKeyWhenTheFirstRequestIsCancelled() {

        final Sinks.Empty<Void> never = Sinks.empty();
        final IdempotencyWebFilter filter = filter();
        final Disposable first = filter.filter(exchange(ALICE), new Handler(never.asMono())).subscribe();
        first.dispose();

        final Handler retry = new Handler(null);
        filter.filter(exchange(ALICE), retry).block();

        assertThat(retry.calls).as("the cancelled request did not keep the key").hasValue(1);
    }

    private static IdempotencyWebFilter filter() {

        return new IdempotencyWebFilter(
            new InMemoryReactiveIdempotencyStore(TTL, MAX_ENTRIES, InFlightKeys.DEFAULT_TIMEOUT), "bulk",
            exchange -> Mono.just(Boolean.TRUE));
    }

    private static MockServerWebExchange exchange(final String caller) {

        final Principal principal = () -> caller;
        return MockServerWebExchange
            .builder(
                MockServerHttpRequest.post(PATH).header(IdempotencyWebFilter.IDEMPOTENCY_KEY_HEADER, KEY).body(BODY))
            .principal(principal)
            .build();
    }

    /** The downstream handler: counts its calls, optionally waits for a gate, answers {@code 201}. */
    private static final class Handler implements WebFilterChain {

        /** The number of times the handler ran. */
        private final AtomicInteger calls = new AtomicInteger();

        /** Completes to let the handler answer, or {@code null} to answer at once. */
        private final Mono<Void> gate;

        Handler(final Mono<Void> gate) {

            this.gate = gate;
        }

        @Override
        public Mono<Void> filter(final ServerWebExchange exchange) {

            final int call = calls.incrementAndGet();
            final Mono<Void> held;

            if (gate == null) {

                held = Mono.empty();
            } else {

                held = gate;
            }
            return held.then(Mono.defer(() -> {

                exchange.getResponse().setStatusCode(HttpStatus.CREATED);
                final DataBuffer answer
                    = exchange.getResponse().bufferFactory().wrap(("answer-" + call).getBytes(StandardCharsets.UTF_8));
                return exchange.getResponse().writeWith(Mono.just(answer));
            }));
        }
    }
}
