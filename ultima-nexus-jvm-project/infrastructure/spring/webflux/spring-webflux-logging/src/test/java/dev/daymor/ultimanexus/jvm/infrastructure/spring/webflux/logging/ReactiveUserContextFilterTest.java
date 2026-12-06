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

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveUserContextFilter}, which carries the acting
 * principal on the Reactor context rather than a request-thread-confined MDC.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveUserContextFilterTest {

    /** The request path the exchanges are built for. */
    private static final String PATH = "/api/orders";

    /** The principal's name, the value the filter binds. */
    private static final String USER_NAME = "ada";

    @Test
    @DisplayName("Should bind the principal name where a downstream operator can read it")
    void shouldBindPrincipalNameOnContextWhenRequestIsAuthenticated() {

        // Arrange
        final ReactiveUserContextFilter filter = new ReactiveUserContextFilter(accessorFor(principal()));
        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(PATH).build());
        final AtomicReference<String> seenDownstream = new AtomicReference<>();

        // Act
        StepVerifier.create(filter.filter(exchange, contextReadingChain(seenDownstream))).verifyComplete();

        // Assert
        assertThat(seenDownstream.get()).as("a downstream operator must see the acting principal").isEqualTo(USER_NAME);
    }

    @Test
    @DisplayName("Should bind nothing when the request is anonymous")
    void shouldBindNothingWhenRequestIsAnonymous() {

        // Arrange
        final ReactiveUserContextFilter filter = new ReactiveUserContextFilter(accessorFor(null));
        final MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(PATH).build());
        final AtomicReference<String> seenDownstream = new AtomicReference<>();

        // Act
        StepVerifier.create(filter.filter(exchange, contextReadingChain(seenDownstream))).verifyComplete();

        // Assert — a public endpoint logs no user.name key at all, rather than an empty one.
        assertThat(seenDownstream.get()).as("an anonymous request must bind no principal").isNull();
    }

    @Test
    @DisplayName("Should run after the correlation-id filter so every record carries the request id")
    void shouldRunAfterTheCorrelationIdFilter() {

        // Arrange
        final ReactiveUserContextFilter filter = new ReactiveUserContextFilter(accessorFor(principal()));

        // Act + Assert
        assertThat(filter.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 1);
    }

    private static Principal principal() {

        return new Principal("id-1", USER_NAME, Set.of(), Map.of());
    }

    private static SecurityContextAccessor accessorFor(final @Nullable Principal principal) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                return Optional.ofNullable(principal);
            }

            @Override
            public boolean hasRole(final String role) {

                return false;
            }

            @Override
            public Set<String> currentRoles() {

                return Set.of();
            }
        };
    }

    private static WebFilterChain contextReadingChain(final AtomicReference<String> seen) {

        return exchange -> Mono.deferContextual(context -> {

            seen.set(context.getOrDefault(UserContextThreadLocalAccessor.CONTEXT_KEY, null));
            return Mono.empty();
        });
    }
}
