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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest.Idempotent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link MappedIdempotentHandlers}: only a handler method carrying {@link Idempotent} is reported, and a
 * mapping that fails to resolve a request never breaks it.
 */
class MappedIdempotentHandlersTest {

    /** The name of the marked handler method. */
    private static final String MARKED = "marked";

    /** The name of the unmarked handler method. */
    private static final String PLAIN = "plain";

    @Test
    @DisplayName("Should report a handler method that carries the marker")
    void shouldReportMarkedHandler() throws NoSuchMethodException {

        final HandlerMethod handler = handlerOf(MARKED);
        final HandlerMapping mapping = exchange -> Mono.just(handler);

        StepVerifier.create(lookup(mapping).replayable(exchange())).expectNext(true).verifyComplete();
    }

    @Test
    @DisplayName("Should not report a handler method without the marker")
    void shouldNotReportUnmarkedHandler() throws NoSuchMethodException {

        final HandlerMethod handler = handlerOf(PLAIN);
        final HandlerMapping mapping = exchange -> Mono.just(handler);

        StepVerifier.create(lookup(mapping).replayable(exchange())).expectNext(false).verifyComplete();
    }

    @Test
    @DisplayName("Should not report a request no mapping resolves")
    void shouldNotReportUnresolvedRequest() {

        final HandlerMapping mapping = exchange -> Mono.empty();

        StepVerifier.create(lookup(mapping).replayable(exchange())).expectNext(false).verifyComplete();
    }

    @Test
    @DisplayName("Should skip a mapping that fails and use the next one")
    void shouldSkipFailingMapping() throws NoSuchMethodException {

        final HandlerMapping failing = exchange -> Mono.error(new IllegalStateException("not allowed"));
        final HandlerMethod handler = handlerOf(MARKED);
        final HandlerMapping working = exchange -> Mono.just(handler);
        final MappedIdempotentHandlers handlers = new MappedIdempotentHandlers(() -> List.of(failing, working));

        StepVerifier.create(handlers.replayable(exchange())).expectNext(true).verifyComplete();
    }

    @Test
    @DisplayName("Should not report a handler that is not a handler method")
    void shouldNotReportOtherHandlers() {

        final HandlerMapping mapping = exchange -> Mono.just(new Object());

        assertThat(lookup(mapping).replayable(exchange()).block()).isFalse();
    }

    private static MappedIdempotentHandlers lookup(final HandlerMapping mapping) {

        return new MappedIdempotentHandlers(() -> List.of(mapping));
    }

    private static MockServerWebExchange exchange() {

        return MockServerWebExchange.from(MockServerHttpRequest.post("/api/items"));
    }

    private static HandlerMethod handlerOf(final String method) throws NoSuchMethodException {

        return new HandlerMethod(new Controller(), Controller.class.getDeclaredMethod(method));
    }

    /** A controller with one marked and one unmarked write. */
    static final class Controller {

        /** A marked write. */
        @Idempotent
        void marked() {

            // No behaviour: only the annotation matters.
        }

        /** An unmarked write. */
        void plain() {

            // No behaviour: only the annotation matters.
        }
    }
}
