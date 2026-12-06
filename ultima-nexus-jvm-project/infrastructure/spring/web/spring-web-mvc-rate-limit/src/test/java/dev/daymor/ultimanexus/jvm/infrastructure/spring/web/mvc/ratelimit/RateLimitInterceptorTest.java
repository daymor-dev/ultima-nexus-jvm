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
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import jakarta.servlet.ServletException;

import io.github.bucket4j.Bucket;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.BucketProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.ClientAddresses;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitThrottle;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimitVerdict;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitInterceptorTest {

    /** Client identifier reused across the exhaustion sequence so the bucket is shared. */
    private static final String SHARED_CLIENT = "client-shared";

    /** Tokens a second the throttled endpoint refills, so an exhausted caller waits a tenth of a second. */
    private static final int THROTTLED_RATE = 10;

    /** Client whose throttled buckets the throttle tests exhaust. */
    private static final String THROTTLED_CLIENT = "client-throttled";

    /** The interceptor under test. */
    private RateLimitInterceptor interceptor;

    @BeforeEach
    void setUp() {

        interceptor = new RateLimitInterceptor(new InMemoryBucketProvider(),
            new DefaultRateLimitKeyResolver("X-API-Key", "X-Tenant-ID", new ClientAddresses(List.of())),
            new RateLimitProblemWriter(), RateLimitThrottle.defaults());
    }

    @Test
    void shouldProceedAndAddObservabilityHeadersWhenWithinLimit()
        throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(LimitedController.class);
        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("client-one");
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceed = interceptor.preHandle(request, response, handler);

        assertThat(proceed).isTrue();
        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isEqualTo("2");
        assertThat(response.getHeader(RateLimitVerdict.REMAINING_HEADER)).isEqualTo("1");
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    }

    @Test
    void shouldRejectWithProblemBodyWhenLimitExhausted() throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(LimitedController.class);
        final boolean firstProceed = preHandleFrom(handler, SHARED_CLIENT, new MockHttpServletResponse());
        final boolean secondProceed = preHandleFrom(handler, SHARED_CLIENT, new MockHttpServletResponse());
        final MockHttpServletResponse response = new MockHttpServletResponse();
        final boolean thirdProceed = preHandleFrom(handler, SHARED_CLIENT, response);

        assertThat(firstProceed).isTrue();
        assertThat(secondProceed).isTrue();
        assertThat(thirdProceed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(response.getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isNotNull();
        assertThat(response.getContentAsString()).contains("\"status\":429")
            .contains("\"title\":\"Too Many Requests\"");
    }

    @Test
    void shouldNotLimitWhenHandlerCarriesNoMarker() throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(PlainController.class);
        final MockHttpServletRequest request = new MockHttpServletRequest();
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceed = interceptor.preHandle(request, response, handler);

        assertThat(proceed).isTrue();
        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isNull();
    }

    @Test
    void shouldPreferMethodMarkerOverClassMarker() throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(MethodOverrideController.class);
        final MockHttpServletResponse response = new MockHttpServletResponse();

        preHandleFrom(handler, "client-three", response);

        assertThat(response.getHeader(RateLimitVerdict.LIMIT_HEADER)).isEqualTo("5");
    }

    @Test
    void shouldHoldThrottledRequestUntilTokenRefills() throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(ThrottledController.class);
        final MockHttpServletResponse spender = new MockHttpServletResponse();

        for (int spent = 0; spent < THROTTLED_RATE; spent++) {

            preHandleFrom(handler, THROTTLED_CLIENT, spender);
        }
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceed = preHandleFrom(handler, THROTTLED_CLIENT, response);

        assertThat(proceed).isTrue();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getHeader(RateLimitVerdict.REMAINING_HEADER)).isEqualTo("0");
    }

    @Test
    void shouldRefuseThrottledRequestWhenRefillExceedsMaximumWait()
        throws ServletException, IOException, NoSuchMethodException {

        final HandlerMethod handler = handlerMethodOn(SlowThrottledController.class);
        preHandleFrom(handler, THROTTLED_CLIENT, new MockHttpServletResponse());
        final MockHttpServletResponse response = new MockHttpServletResponse();

        final boolean proceed = preHandleFrom(handler, THROTTLED_CLIENT, response);

        assertThat(proceed).isFalse();
        assertThat(response.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isNotNull();
    }

    private
        boolean preHandleFrom(final HandlerMethod handler, final String client, final MockHttpServletResponse response)
            throws ServletException, IOException {

        final MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr(client);
        return interceptor.preHandle(request, response, handler);
    }

    private static HandlerMethod handlerMethodOn(final Class<?> controllerClass) throws NoSuchMethodException {

        final Object controller = instantiate(controllerClass);
        final Method method = controllerClass.getMethod("handle");
        return new HandlerMethod(controller, method);
    }

    private static Object instantiate(final Class<?> controllerClass) {

        try {

            return controllerClass.getDeclaredConstructor().newInstance();
        } catch (final ReflectiveOperationException ex) {

            throw new IllegalStateException(ex);
        }
    }

    /**
     * Real Bucket4j in-memory backend keyed per bucket so the
     * interceptor exercises live token consumption across requests.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class InMemoryBucketProvider implements BucketProvider {

        /** Per-key live buckets, mirroring the Caffeine backend. */
        private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

        @Override
        public Bucket resolveBucket(final String bucketKey, final RateLimitPolicy policy) {

            return buckets.computeIfAbsent(bucketKey,
                key -> Bucket.builder().addLimit(BucketProvider.configurationFor(policy).getBandwidths()[0]).build());
        }
    }

    @RateLimited("2/minute")
    static final class LimitedController {

        public void handle() {

            // Endpoint body irrelevant to the interceptor test
        }
    }

    @RateLimited(value = "10/second", onExceed = "THROTTLE")
    static final class ThrottledController {

        public void handle() {

            // Throttled endpoint: a refill a tenth of a second away is waited for
        }
    }

    @RateLimited(value = "1/minute", onExceed = "THROTTLE")
    static final class SlowThrottledController {

        public void handle() {

            // Throttled endpoint whose refill lies beyond the default maximum wait
        }
    }

    static final class PlainController {

        public void handle() {

            // Un-limited endpoint
        }
    }

    @RateLimited("100/minute")
    static final class MethodOverrideController {

        @RateLimited("5/minute")
        public void handle() {

            // Method marker overrides the class marker
        }
    }
}
