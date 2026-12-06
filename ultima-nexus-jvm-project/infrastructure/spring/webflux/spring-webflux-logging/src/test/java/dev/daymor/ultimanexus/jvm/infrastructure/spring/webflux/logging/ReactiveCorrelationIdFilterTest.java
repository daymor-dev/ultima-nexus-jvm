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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveCorrelationIdFilter}, which resolves the
 * request id and carries it on the Reactor context rather than a thread-local.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveCorrelationIdFilterTest {

    /** A caller-supplied request id. */
    private static final String CALLER_ID = "caller-supplied-id";

    /** The trace-id segment of the traceparent below. */
    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";

    /** A valid W3C traceparent carrying {@link #TRACE_ID}. */
    private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";

    /** The path every scenario requests. */
    private static final String PATH = "/items";

    /** The filter under test. */
    private final ReactiveCorrelationIdFilter filter = new ReactiveCorrelationIdFilter();

    @Test
    void shouldReuseTheCallersRequestIdWhenOneIsSupplied() {

        // Arrange
        final MockServerWebExchange exchange = exchangeWith(
            MockServerHttpRequest.get(PATH).header(ReactiveCorrelationIdFilter.REQUEST_ID_HEADER, CALLER_ID).build());

        // Act + Assert
        StepVerifier.create(filter.filter(exchange, capturingChain())).verifyComplete();
        assertThat(boundId(exchange)).as("the caller's id must be honoured, not replaced").isEqualTo(CALLER_ID);
    }

    @Test
    void shouldAdoptTheUpstreamTraceIdWhenOnlyTheTraceparentIsSupplied() {

        // Arrange
        final MockServerWebExchange exchange = exchangeWith(MockServerHttpRequest.get(PATH)
            .header(ReactiveCorrelationIdFilter.TRACEPARENT_HEADER, TRACEPARENT)
            .build());

        // Act + Assert — adopting the upstream trace keeps one story, rather than forking a new id.
        StepVerifier.create(filter.filter(exchange, capturingChain())).verifyComplete();
        assertThat(boundId(exchange)).as("the upstream trace id must be preserved").isEqualTo(TRACE_ID);
    }

    @Test
    void shouldGenerateAnIdWhenTheCallerSuppliesNone() {

        // Arrange
        final MockServerWebExchange exchange = exchangeWith(MockServerHttpRequest.get(PATH).build());

        // Act
        StepVerifier.create(filter.filter(exchange, capturingChain())).verifyComplete();

        // Assert
        final String generated = boundId(exchange);
        assertThat(generated).as("an id is always present").isNotBlank();
        assertThat(UUID.fromString(generated)).as("and is a well-formed UUID when generated").isNotNull();
    }

    @Test
    void shouldPutTheIdOnTheReactorContextSoItSurvivesEveryThreadHop() {

        // Arrange
        final MockServerWebExchange exchange = exchangeWith(
            MockServerHttpRequest.get(PATH).header(ReactiveCorrelationIdFilter.REQUEST_ID_HEADER, CALLER_ID).build());
        final AtomicReference<String> seenDownstream = new AtomicReference<>();

        // Act — a downstream operator reads the id back out of the Reactor context, which is the
        // only carrier that follows a reactive request across the threads it may hop between.
        final WebFilterChain readsTheContext = ignored -> Mono.deferContextual(context -> {

            seenDownstream.set(context.getOrDefault(CorrelationIdThreadLocalAccessor.CONTEXT_KEY, null));
            return Mono.empty();
        });

        // Assert
        StepVerifier.create(filter.filter(exchange, readsTheContext)).verifyComplete();
        assertThat(seenDownstream.get()).as("a downstream operator must see the id on the context")
            .isEqualTo(CALLER_ID);
        assertThat(boundId(exchange)).as("and it is echoed back so the caller can correlate").isEqualTo(CALLER_ID);
    }

    @Test
    void shouldRunBeforeEveryOtherFilterSoNothingLogsWithoutTheId() {

        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    private static MockServerWebExchange exchangeWith(final MockServerHttpRequest request) {

        return MockServerWebExchange.from(request);
    }

    private static String boundId(final ServerWebExchange exchange) {

        return exchange.getResponse().getHeaders().getFirst(ReactiveCorrelationIdFilter.REQUEST_ID_HEADER);
    }

    private static WebFilterChain capturingChain() {

        return exchange -> Mono.empty();
    }
}
