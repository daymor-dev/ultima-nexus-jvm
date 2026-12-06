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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.deprecation;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DeprecationHeaderWebFilter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DeprecationHeaderWebFilterTest {

    /** Unix-epoch seconds for {@code 2026-06-01T00:00:00Z}. */
    private static final String DEPRECATION_VALUE = "@1780272000";

    /** The IMF-fixdate rendering of {@code 2026-12-31}. */
    private static final String SUNSET_VALUE = "Thu, 31 Dec 2026 00:00:00 GMT";

    /** The successor URL the fixtures name. */
    private static final String SUCCESSOR = "https://api.example.com/v2/tags";

    /** The Link value naming the successor. */
    private static final String LINK_VALUE = "<" + SUCCESSOR + ">; rel=\"successor-version\"";

    @Test
    void shouldEmitAllThreeHeadersWhenTheControllerIsDeprecated() {

        final HttpHeaders headers = headersFor(handlerOn(new FullyDeprecated()));

        assertThat(headers.getFirst(DeprecationHeaderWebFilter.DEPRECATION_HEADER)).isEqualTo(DEPRECATION_VALUE);
        assertThat(headers.getFirst(DeprecationHeaderWebFilter.SUNSET_HEADER)).isEqualTo(SUNSET_VALUE);
        assertThat(headers.get(DeprecationHeaderWebFilter.LINK_HEADER)).containsExactly(LINK_VALUE);
    }

    @Test
    void shouldEmitOnlyTheHeadersWhoseAttributeIsSet() {

        final HttpHeaders headers = headersFor(handlerOn(new DeprecationOnly()));

        assertThat(headers.getFirst(DeprecationHeaderWebFilter.DEPRECATION_HEADER)).isEqualTo(DEPRECATION_VALUE);
        assertThat(headers.containsHeader(DeprecationHeaderWebFilter.SUNSET_HEADER)).isFalse();
        assertThat(headers.containsHeader(DeprecationHeaderWebFilter.LINK_HEADER)).isFalse();
    }

    @Test
    void shouldLetTheMethodAnnotationOverrideTheClassOne() {

        final HttpHeaders headers = headersFor(handlerOn(new MethodOverrides()));

        assertThat(headers.getFirst(DeprecationHeaderWebFilter.SUNSET_HEADER))
            .isEqualTo("Sat, 30 Jun 2029 00:00:00 GMT");
        assertThat(headers.containsHeader(DeprecationHeaderWebFilter.DEPRECATION_HEADER)).isFalse();
    }

    @Test
    void shouldEmitNothingWhenTheControllerIsNotDeprecated() {

        assertThat(headersFor(handlerOn(new Plain())).headerNames()).isEmpty();
    }

    @Test
    void shouldDropMalformedDateRatherThanFailTheRequest() {

        final AtomicBoolean reached = new AtomicBoolean();
        final HttpHeaders headers = headersFor(handlerOn(new MalformedDates()), reached);

        assertThat(reached).as("an advisory header never refuses the request").isTrue();
        assertThat(headers.containsHeader(DeprecationHeaderWebFilter.DEPRECATION_HEADER)).isFalse();
        assertThat(headers.containsHeader(DeprecationHeaderWebFilter.SUNSET_HEADER)).isFalse();
    }

    @Test
    void shouldEmitNothingAndReachTheChainWhenNoHandlerResolves() {

        final AtomicBoolean reached = new AtomicBoolean();

        assertThat(headersFor(null, reached).headerNames()).isEmpty();
        assertThat(reached).isTrue();
    }

    private static HttpHeaders headersFor(final @Nullable Object handler) {

        return headersFor(handler, new AtomicBoolean());
    }

    private static HttpHeaders headersFor(final @Nullable Object handler, final AtomicBoolean reached) {

        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/tags"));
        final HandlerMapping mapping = candidate -> Mono.justOrEmpty(handler);
        final WebFilterChain chain = candidate -> {

            reached.set(true);
            return Mono.empty();
        };

        new DeprecationHeaderWebFilter(mapping).filter(exchange, chain).block();
        return exchange.getResponse().getHeaders();
    }

    private static HandlerMethod handlerOn(final Object bean) {

        try {

            final Method method = bean.getClass().getMethod("handle");
            return new HandlerMethod(bean, method);
        } catch (final NoSuchMethodException exception) {

            throw new IllegalStateException(exception);
        }
    }

    /** A controller deprecated with every attribute. */
    @DeprecatedApi(deprecatedSince = "2026-06-01", sunsetAt = "2026-12-31", replacedBy = SUCCESSOR)
    public static final class FullyDeprecated {

        /** A handler. */
        public void handle() {

            // Not exercised
        }
    }

    /** A controller deprecated with a date only. */
    @DeprecatedApi(deprecatedSince = "2026-06-01")
    public static final class DeprecationOnly {

        /** A handler. */
        public void handle() {

            // Not exercised
        }
    }

    /** A deprecated controller whose handler declares its own sunset. */
    @DeprecatedApi(deprecatedSince = "2026-06-01")
    public static final class MethodOverrides {

        /** A handler that replaces the class-level headers. */
        @DeprecatedApi(sunsetAt = "2029-06-30")
        public void handle() {

            // Not exercised
        }
    }

    /** A controller carrying no marker. */
    public static final class Plain {

        /** A handler. */
        public void handle() {

            // Not exercised
        }
    }

    /** A controller whose dates cannot be read. */
    @DeprecatedApi(deprecatedSince = "yesterday", sunsetAt = "2026-13-45")
    public static final class MalformedDates {

        /** A handler. */
        public void handle() {

            // Not exercised
        }
    }
}
