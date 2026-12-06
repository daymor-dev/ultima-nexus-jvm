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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.ratelimit;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.ServletException;

import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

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
 * Tests for {@link RouteRateLimitFilter}, the servlet filter limiting routes
 * that no handler serves.
 *
 * <p>
 * Pins that a limited route actually refuses once exhausted, that an unlimited
 * path is never touched, that the counting is per client, and that a forged
 * {@code X-Forwarded-For} cannot buy a caller a fresh bucket.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RouteRateLimitFilterTest {

    /** How many requests the route allows per window. */
    private static final int LIMIT = 2;

    /** The limited route's pattern. */
    private static final String ROUTE_PATTERN = "/oauth2/broker/**";

    /** A path under the limited route. */
    private static final String LIMITED_PATH = "/oauth2/broker/token";

    /** A path under no route. */
    private static final String FREE_PATH = "/api/tracks";

    /** The context path the application is deployed under. */
    private static final String CONTEXT_PATH = "/app";

    /** The request method. */
    private static final String POST = "POST";

    /** Prefix the caller addresses are built from, in the RFC 5737 documentation range. */
    private static final String ADDRESS_PREFIX = "198.51.100.";

    /** The address most requests come from. */
    private static final String CALLER = ADDRESS_PREFIX + 7;

    /** A second caller. */
    private static final String OTHER_CALLER = ADDRESS_PREFIX + 8;

    /** The filter under test: two requests a minute on the broker routes, no trusted proxy. */
    private final RouteRateLimitFilter filter = new RouteRateLimitFilter(new InMemoryBucketProvider(),
        new RouteRateLimits(List.of(new RouteRateLimit("broker", List.of(ROUTE_PATTERN),
            new RateLimitPolicy(LIMIT, LIMIT, RateLimitWindow.MINUTE, RateLimitPolicy.ExceedAction.REJECT)))),
        new ClientAddresses(List.of()), new RateLimitProblemWriter(), RateLimitThrottle.defaults());

    @Test
    void shouldPassRequestThroughWithHeadersWhileTokensRemain() throws ServletException, IOException {

        // Arrange
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // Act
        filter.doFilter(request(LIMITED_PATH, CALLER), response, chain);

        // Assert
        assertThat(chain.getRequest()).as("a caller within its limit was not passed on").isNotNull();
        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isEqualTo(String.valueOf(LIMIT));
        assertThat(response.getHeader(RateLimitVerdict.REMAINING_HEADER)).isEqualTo(String.valueOf(LIMIT - 1));
    }

    @Test
    void shouldRefuseWithProblemBodyOnceRouteIsExhausted() throws ServletException, IOException {

        // Arrange
        spend(CALLER);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // Act
        filter.doFilter(request(LIMITED_PATH, CALLER), response, chain);

        // Assert
        assertThat(chain.getRequest()).as("an exhausted caller went on down the chain").isNull();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isNotNull();
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getContentAsString()).contains("\"status\":429");
    }

    @Test
    void shouldLeavePathUnderNoRouteUntouched() throws ServletException, IOException {

        // Arrange
        spend(CALLER);
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final MockFilterChain chain = new MockFilterChain();

        // Act
        filter.doFilter(request(FREE_PATH, CALLER), response, chain);

        // Assert
        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isNull();
    }

    @Test
    void shouldCountEachClientSeparately() throws ServletException, IOException {

        // Arrange
        spend(CALLER);
        final MockFilterChain chain = new MockFilterChain();

        // Act
        filter.doFilter(request(LIMITED_PATH, OTHER_CALLER), new MockHttpServletResponse(), chain);

        // Assert
        assertThat(chain.getRequest()).as("one caller's limit refused another").isNotNull();
    }

    @Test
    void shouldNotBuyFreshBucketWithForgedForwardedHeader() throws ServletException, IOException {

        // Arrange
        spend(CALLER);
        final MockHttpServletRequest forged = request(LIMITED_PATH, CALLER);
        forged.addHeader(ClientAddresses.X_FORWARDED_FOR, OTHER_CALLER);
        final MockFilterChain chain = new MockFilterChain();

        // Act
        filter.doFilter(forged, new MockHttpServletResponse(), chain);

        // Assert
        assertThat(chain.getRequest()).as("a forged header escaped the limit").isNull();
    }

    @Test
    void shouldMatchRoutesBelowTheContextPath() throws ServletException, IOException {

        // Arrange
        final MockHttpServletRequest request = new MockHttpServletRequest(POST, CONTEXT_PATH + LIMITED_PATH);
        request.setContextPath(CONTEXT_PATH);
        request.setRemoteAddr(CALLER);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        filter.doFilter(request, response, new MockFilterChain());

        // Assert
        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isEqualTo(String.valueOf(LIMIT));
    }

    /**
     * Spends a caller's whole allowance on the limited route.
     *
     * @param  caller           The caller's address.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private void spend(final String caller) throws ServletException, IOException {

        for (int spent = 0; spent < LIMIT; spent++) {

            send(request(LIMITED_PATH, caller));
        }
    }

    /**
     * Sends a request through the filter, into a fresh response and chain.
     *
     * @param  request          The request.
     * @throws IOException      Propagated from the servlet API.
     * @throws ServletException Propagated from the servlet API.
     */
    private void send(final MockHttpServletRequest request) throws ServletException, IOException {

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
    }

    /**
     * A request for a path from a caller.
     *
     * @param  path   The path.
     * @param  caller The caller's socket address.
     * @return        The request.
     */
    private static MockHttpServletRequest request(final String path, final String caller) {

        final MockHttpServletRequest request = new MockHttpServletRequest(POST, path);
        request.setRemoteAddr(caller);

        return request;
    }

    /** A live Bucket4j backend keyed per bucket, so tokens really run out across requests. */
    private static final class InMemoryBucketProvider implements BucketProvider {

        /** The buckets handed out so far. */
        private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

        @Override
        public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

            return buckets.computeIfAbsent(bucketKey,
                key -> Bucket.builder().addLimit(BucketProvider.configurationFor(policy).getBandwidths()[0]).build());
        }
    }
}
