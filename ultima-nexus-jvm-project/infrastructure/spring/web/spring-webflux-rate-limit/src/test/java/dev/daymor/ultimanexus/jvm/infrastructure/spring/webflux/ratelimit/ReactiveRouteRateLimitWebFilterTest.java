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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.ratelimit;

import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.local.LocalBucketBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitWindow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimit;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RouteRateLimits;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactiveRouteRateLimitWebFilter}, the reactive filter
 * limiting routes that no handler serves.
 *
 * <p>
 * The routes it exists for are served inside Spring Security's chain, so the
 * order is pinned alongside the behaviour: a filter that ran after security
 * would count nothing on them.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveRouteRateLimitWebFilterTest {

    /** How many requests the route allows per window. */
    private static final int LIMIT = 2;

    /** Tokens a second the throttled route refills. */
    private static final int THROTTLED_RATE = 10;

    /** A path under the limited route. */
    private static final String LIMITED_PATH = "/oauth2/broker/token";

    /** A path under no route. */
    private static final String FREE_PATH = "/api/tracks";

    /** Prefix the caller addresses are built from. */
    private static final String ADDRESS_PREFIX = "198.51.100.";

    /** The address most requests come from. */
    private static final String CALLER = ADDRESS_PREFIX + 7;

    /** A second caller. */
    private static final String OTHER_CALLER = ADDRESS_PREFIX + 8;

    /** Any source port; only the address is counted. */
    private static final int SOURCE_PORT = 40_000;

    /** Spring Security's {@code WebFilterChainProxy} order, which this filter must precede. */
    private static final int SECURITY_ORDER = -100;

    /** The filter under test: two requests a minute on the broker routes, no trusted proxy. */
    private final ReactiveRouteRateLimitWebFilter filter
        = new ReactiveRouteRateLimitWebFilter(new LocalBucketProvider(),
            new RouteRateLimits(List.of(new RouteRateLimit("broker", List.of("/oauth2/broker/**"),
                new RateLimitPolicy(LIMIT, LIMIT, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT)))),
            new ClientAddresses(List.of()), RateLimitThrottle.defaults());

    @Test
    @DisplayName("Should pass a request through with the rate-limit headers while tokens remain")
    void shouldPassRequestThroughWhileTokensRemain() {

        // Arrange
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange exchange = exchange(LIMITED_PATH, CALLER);

        // Act
        filter.filter(exchange, chain).block();

        // Assert
        assertThat(chain.called()).isTrue();
        assertThat(exchange.getResponse().getHeaders().getFirst(RateLimitVerdict.LIMIT_HEADER))
            .isEqualTo(String.valueOf(LIMIT));
    }

    @Test
    @DisplayName("Should refuse with 429 and a problem body once the route is exhausted")
    void shouldRefuseOnceRouteIsExhausted() {

        // Arrange
        spend(CALLER);
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange exhausted = exchange(LIMITED_PATH, CALLER);

        // Act
        filter.filter(exhausted, chain).block();

        // Assert
        assertThat(chain.called()).as("an exhausted caller reached the broker").isFalse();
        assertThat(exhausted.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exhausted.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isNotNull();
        assertThat(exhausted.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    @DisplayName("Should hold a request on a throttled route until its token refills")
    void shouldHoldRequestOnThrottledRouteUntilTokenRefills() {

        // Arrange — ten tokens a second, so an exhausted caller waits a tenth of a second rather than being refused
        final ReactiveRouteRateLimitWebFilter throttled = new ReactiveRouteRateLimitWebFilter(new LocalBucketProvider(),
            new RouteRateLimits(List.of(new RouteRateLimit("sign-in", List.of(LIMITED_PATH),
                new RateLimitPolicy(THROTTLED_RATE, THROTTLED_RATE, RateLimitWindow.SECOND,
                    RateLimitPolicy.ExceedAction.THROTTLE)))),
            new ClientAddresses(List.of()), RateLimitThrottle.defaults());

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < THROTTLED_RATE; spent++) {

            throttled.filter(exchange(LIMITED_PATH, CALLER), spender).block();
        }
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange waiting = exchange(LIMITED_PATH, CALLER);

        // Act
        throttled.filter(waiting, chain).block();

        // Assert
        assertThat(chain.called()).as("a throttled caller was refused instead of waiting").isTrue();
        assertThat(waiting.getResponse().getHeaders().getFirst(RateLimitVerdict.REMAINING_HEADER)).isEqualTo("0");
    }

    @Test
    @DisplayName("Should leave a path under no route untouched")
    void shouldLeavePathUnderNoRouteUntouched() {

        // Arrange
        spend(CALLER);
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange exchange = exchange(FREE_PATH, CALLER);

        // Act
        filter.filter(exchange, chain).block();

        // Assert
        assertThat(chain.called()).isTrue();
        assertThat(exchange.getResponse().getHeaders().getFirst(RateLimitVerdict.LIMIT_HEADER)).isNull();
    }

    @Test
    @DisplayName("Should count each client separately")
    void shouldCountEachClientSeparately() {

        // Arrange
        spend(CALLER);
        final RecordingChain chain = new RecordingChain();

        // Act
        filter.filter(exchange(LIMITED_PATH, OTHER_CALLER), chain).block();

        // Assert
        assertThat(chain.called()).as("one caller's limit refused another").isTrue();
    }

    @Test
    @DisplayName("Should not let a forged forwarded address buy a fresh bucket")
    void shouldNotBuyFreshBucketWithForgedForwardedHeader() {

        // Arrange
        spend(CALLER);
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange forged = MockServerWebExchange.from(MockServerHttpRequest.post(LIMITED_PATH)
            .remoteAddress(new InetSocketAddress(CALLER, SOURCE_PORT))
            .header(ClientAddresses.X_FORWARDED_FOR, OTHER_CALLER));

        // Act
        filter.filter(forged, chain).block();

        // Assert
        assertThat(chain.called()).as("a forged header escaped the limit").isFalse();
    }

    @Test
    @DisplayName("Should run ahead of Spring Security's filter chain")
    void shouldRunAheadOfSecurityChain() {

        // Act and Assert
        assertThat(filter.getOrder()).isLessThan(SECURITY_ORDER).isGreaterThan(Ordered.HIGHEST_PRECEDENCE);
    }

    /**
     * Spends a caller's whole allowance on the limited route.
     *
     * @param caller The caller's address.
     */
    private void spend(final String caller) {

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < LIMIT; spent++) {

            filter.filter(exchange(LIMITED_PATH, caller), spender).block();
        }
    }

    /**
     * An exchange for a path from a caller.
     *
     * @param  path   The path.
     * @param  caller The caller's socket address.
     * @return        The exchange.
     */
    private static ServerWebExchange exchange(final String path, final String caller) {

        return MockServerWebExchange
            .from(MockServerHttpRequest.post(path).remoteAddress(new InetSocketAddress(caller, SOURCE_PORT)));
    }

    /** A chain that records whether the request reached it. */
    private static final class RecordingChain implements WebFilterChain {

        /** Whether the chain was entered. */
        private boolean entered;

        @Override
        public Mono<Void> filter(final ServerWebExchange exchange) {

            entered = true;
            return Mono.empty();
        }

        /**
         * Whether the request went on down the chain.
         *
         * @return Whether it did.
         */
        boolean called() {

            return entered;
        }
    }

    /** An in-memory bucket backend, so the test needs no cache library. */
    private static final class LocalBucketProvider implements BucketProvider {

        /** The buckets handed out so far. */
        private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

        @Override
        public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

            return buckets.computeIfAbsent(bucketKey, key -> new LocalBucketBuilder().addLimit(
                limit -> limit.capacity(policy.capacity()).refillGreedy(policy.refillTokens(), policy.windowDuration()))
                .build());
        }
    }
}
