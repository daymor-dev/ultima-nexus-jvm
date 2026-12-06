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

import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.local.LocalBucketBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ReactiveRateLimitWebFilter}.
 *
 * <p>
 * The capability this pins did not exist: {@code @RateLimit} was enforced only
 * by a servlet {@code HandlerInterceptor}, so on a reactive application the
 * annotation was accepted and nothing counted. The case worth pinning hardest
 * is therefore the simplest — that exceeding the limit actually refuses — plus
 * the two ways enforcement could silently vanish again: an unannotated handler
 * and a request that maps to no handler at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveRateLimitWebFilterTest {

    /** The path the fake handler is mapped at. */
    private static final String PATH = "/api/tracks";

    /** How many requests the limited handler allows per window. */
    private static final int LIMIT = 2;

    /** The header carrying an API key. */
    private static final String API_KEY_HEADER = "X-API-Key";

    /** The header carrying a tenant identifier. */
    private static final String TENANT_HEADER = "X-Tenant-ID";

    /** Prefix the caller addresses are built from, so neither is a hard-coded literal. */
    private static final String CALLER_PREFIX = "10.0.0.";

    /** The address most requests come from. */
    private static final String CALLER = CALLER_PREFIX + 1;

    /** A second caller, counted against its own bucket. */
    private static final String OTHER_CALLER = CALLER_PREFIX + 2;

    /** The reverse proxy trusted to name the caller. */
    private static final String PROXY = CALLER_PREFIX + 254;

    /** Any source port; only the address is counted. */
    private static final int SOURCE_PORT = 40_000;

    /** The method name every fixture controller exposes. */
    private static final String HANDLER_METHOD = "list";

    @Test
    @DisplayName("Should pass a request through while tokens remain")
    void shouldPassRequestThroughWhileTokensRemain() {

        // Arrange
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange exchange = exchangeFor(PATH);

        // Act
        filterFor(limitedHandler()).filter(exchange, chain).block();

        // Assert
        assertThat(chain.called()).as("a caller within its limit was not passed through").isTrue();
        assertThat(exchange.getResponse().getHeaders().getFirst(RateLimitVerdict.LIMIT_HEADER))
            .isEqualTo(String.valueOf(LIMIT));
    }

    @Test
    @DisplayName("Should refuse with 429 once the limit is exhausted")
    void shouldRefuseOnceTheLimitIsExhausted() {

        // Arrange — the whole point of the module: on the reactive stack this used to never happen
        final ReactiveRateLimitWebFilter filter = filterFor(limitedHandler());

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < LIMIT; spent++) {

            filter.filter(exchangeFor(PATH), spender).block();
        }
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange exhausted = exchangeFor(PATH);

        // Act
        filter.filter(exhausted, chain).block();

        // Assert
        assertThat(chain.called()).as("an exhausted caller reached the handler").isFalse();
        assertThat(exhausted.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exhausted.getResponse().getHeaders().getFirst("Retry-After")).isNotNull();
    }

    @Test
    @DisplayName("Should pass through a handler that declares no limit")
    void shouldPassThroughHandlerWithoutLimit() {

        // Arrange
        final RecordingChain chain = new RecordingChain();

        // Act
        filterFor(unlimitedHandler()).filter(exchangeFor(PATH), chain).block();

        // Assert
        assertThat(chain.called()).as("an unannotated handler was rate limited").isTrue();
    }

    @Test
    @DisplayName("Should pass through a request that maps to no handler")
    void shouldPassThroughRequestWithNoHandler() {

        // Arrange — a static resource or an unmapped path must not be refused by this filter
        final RecordingChain chain = new RecordingChain();
        final ReactiveRateLimitWebFilter filter = new ReactiveRateLimitWebFilter(new LocalBucketProvider(),
            keyResolver(), List.of(exchange -> Mono.empty()), RateLimitThrottle.defaults());

        // Act
        filter.filter(exchangeFor("/favicon.ico"), chain).block();

        // Assert
        assertThat(chain.called()).as("a request with no handler was blocked").isTrue();
    }

    @Test
    @DisplayName("Should count two callers separately")
    void shouldCountTwoCallersSeparately() {

        // Arrange — one caller exhausting its bucket must not refuse everybody else
        final ReactiveRateLimitWebFilter filter = filterFor(limitedHandler());

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < LIMIT; spent++) {

            filter.filter(exchangeFrom(CALLER), spender).block();
        }
        final RecordingChain other = new RecordingChain();

        // Act
        filter.filter(exchangeFrom(OTHER_CALLER), other).block();

        // Assert
        assertThat(other.called()).as("one caller's limit refused another caller").isTrue();
    }

    @Test
    @DisplayName("Should count a forged forwarded address against the caller's own")
    void shouldCountForgedForwardedAddressAgainstCallersOwn() {

        // Arrange — X-Forwarded-For from a peer that is not a trusted proxy is the caller's own claim
        final ReactiveRateLimitWebFilter filter = filterFor(limitedHandler());

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < LIMIT; spent++) {

            filter.filter(exchangeFrom(CALLER), spender).block();
        }
        final RecordingChain chain = new RecordingChain();
        final ServerWebExchange forged = MockServerWebExchange.from(MockServerHttpRequest.get(PATH)
            .remoteAddress(new InetSocketAddress(CALLER, SOURCE_PORT))
            .header(ClientAddresses.X_FORWARDED_FOR, OTHER_CALLER));

        // Act
        filter.filter(forged, chain).block();

        // Assert
        assertThat(chain.called()).as("a forged header bought the caller a fresh bucket").isFalse();
    }

    @Test
    @DisplayName("Should count the forwarded caller when a trusted proxy names it")
    void shouldCountForwardedCallerWhenTrustedProxyNamesIt() {

        // Arrange — behind the proxy every request shares its address; the header tells callers apart
        final ReactiveRateLimitWebFilter filter = filterFor(limitedHandler());

        final RecordingChain spender = new RecordingChain();

        for (int spent = 0; spent < LIMIT; spent++) {

            filter.filter(viaProxy(CALLER), spender).block();
        }
        final RecordingChain other = new RecordingChain();

        // Act
        filter.filter(viaProxy(OTHER_CALLER), other).block();

        // Assert
        assertThat(other.called()).as("two callers behind one proxy shared a bucket").isTrue();
    }

    /**
     * A filter whose single mapping always answers the given handler.
     *
     * @param  handler The handler every request maps to.
     * @return         The filter.
     */
    private static ReactiveRateLimitWebFilter filterFor(final HandlerMethod handler) {

        final HandlerMapping mapping = exchange -> Mono.just(handler);

        return new ReactiveRateLimitWebFilter(new LocalBucketProvider(), keyResolver(), List.of(mapping),
            RateLimitThrottle.defaults());
    }

    /**
     * The default resolver, trusting the one proxy.
     *
     * @return The resolver.
     */
    private static DefaultReactiveRateLimitKeyResolver keyResolver() {

        return new DefaultReactiveRateLimitKeyResolver(API_KEY_HEADER, TENANT_HEADER,
            new ClientAddresses(List.of(PROXY)));
    }

    /**
     * An exchange for a path, from a fixed address.
     *
     * @param  path The requested path.
     * @return      The exchange.
     */
    private static ServerWebExchange exchangeFor(final String path) {

        return MockServerWebExchange
            .from(MockServerHttpRequest.get(path).remoteAddress(new InetSocketAddress(CALLER, SOURCE_PORT)));
    }

    /**
     * An exchange from a named caller.
     *
     * @param  caller The caller's address.
     * @return        The exchange.
     */
    private static ServerWebExchange exchangeFrom(final String caller) {

        return MockServerWebExchange
            .from(MockServerHttpRequest.get(PATH).remoteAddress(new InetSocketAddress(caller, SOURCE_PORT)));
    }

    /**
     * An exchange relayed by the trusted proxy on behalf of a caller.
     *
     * @param  caller The caller the proxy names.
     * @return        The exchange.
     */
    private static ServerWebExchange viaProxy(final String caller) {

        return MockServerWebExchange.from(MockServerHttpRequest.get(PATH)
            .remoteAddress(new InetSocketAddress(PROXY, SOURCE_PORT))
            .header(ClientAddresses.X_FORWARDED_FOR, caller));
    }

    /**
     * A handler method carrying a limit.
     *
     * @return The handler.
     */
    private static HandlerMethod limitedHandler() {

        return handlerFor(LimitedController.class, HANDLER_METHOD);
    }

    /**
     * A handler method carrying no limit.
     *
     * @return The handler.
     */
    private static HandlerMethod unlimitedHandler() {

        return handlerFor(UnlimitedController.class, HANDLER_METHOD);
    }

    /**
     * The handler method for a controller method.
     *
     * @param  type   The controller.
     * @param  method The method name.
     * @return        The handler.
     */
    private static HandlerMethod handlerFor(final Class<?> type, final String method) {

        try {

            final Method target = type.getDeclaredMethod(method);
            return new HandlerMethod(type.getDeclaredConstructor().newInstance(), target);
        } catch (final ReflectiveOperationException cause) {

            throw new IllegalStateException("could not build the handler fixture", cause);
        }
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
         * Whether the request reached the handler.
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

    /** A controller carrying a class-level limit. */
    @RateLimited(value = "2/minute", keyBy = "IP")
    public static class LimitedController {

        /**
         * A limited endpoint.
         *
         * @return Nothing.
         */
        public String list() {

            return "";
        }
    }

    /** A controller carrying no limit. */
    public static class UnlimitedController {

        /**
         * An unlimited endpoint.
         *
         * @return Nothing.
         */
        public String list() {

            return "";
        }
    }
}
