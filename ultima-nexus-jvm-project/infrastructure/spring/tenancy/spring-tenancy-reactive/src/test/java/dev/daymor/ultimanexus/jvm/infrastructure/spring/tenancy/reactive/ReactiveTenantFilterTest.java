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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveTenantFilter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveTenantFilterTest {

    /** The tenant header the resolver reads. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** The tenant under test. */
    private static final String ACME = "acme";

    /** The request path under test. */
    private static final String PATH = "/api/orders";

    @Test
    void shouldBindResolvedTenantIntoTheReactorContext() {

        final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.empty());
        final WebFilterChain chain = exchange -> Mono.deferContextual(context -> {

            seen.set(context.getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY));
            return Mono.empty();
        });

        StepVerifier.create(headerResolvingFilter().filter(exchangeWithHeader(ACME), chain)).verifyComplete();

        assertThat(seen.get()).contains(ACME);
    }

    @Test
    void shouldBindNothingWhenNoTenantResolves() {

        final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.of("sentinel"));
        final WebFilterChain chain = exchange -> Mono.deferContextual(context -> {

            seen.set(context.getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY));
            return Mono.empty();
        });

        StepVerifier.create(headerResolvingFilter().filter(exchangeWithHeader(null), chain)).verifyComplete();

        assertThat(seen.get()).isEmpty();
    }

    @Test
    void shouldStillInvokeTheChainWhenNoTenantResolves() {

        final AtomicReference<Boolean> invoked = new AtomicReference<>(false);
        final WebFilterChain chain = exchange -> {

            invoked.set(true);
            return Mono.empty();
        };

        StepVerifier.create(headerResolvingFilter().filter(exchangeWithHeader(null), chain)).verifyComplete();

        assertThat(invoked.get()).isTrue();
    }

    // A private cache keys a reply by its URL; the tenant read from a header changes the reply, so without Vary a
    // client switching tenants would be served the previous tenant's reply.
    @Test
    void shouldVaryTheReplyOnTheTenantHeaderWhetherTheRequestCarriesItOrNot() {

        final ServerWebExchange withTenant = exchangeWithHeader(ACME);
        final ServerWebExchange withoutTenant = exchangeWithHeader(null);

        StepVerifier.create(headerResolvingFilter().filter(withTenant, exchange -> Mono.empty())).verifyComplete();
        StepVerifier.create(headerResolvingFilter().filter(withoutTenant, exchange -> Mono.empty())).verifyComplete();

        assertThat(withTenant.getResponse().getHeaders().getVary()).containsExactly(TENANT_HEADER);
        assertThat(withoutTenant.getResponse().getHeaders().getVary()).containsExactly(TENANT_HEADER);
    }

    @Test
    void shouldNotVaryTheReplyWhenTheResolverReadsNoHeader() {

        final ServerWebExchange exchange = exchangeWithHeader(ACME);

        StepVerifier
            .create(new ReactiveTenantFilter(source -> Optional.of(ACME)).filter(exchange, ignored -> Mono.empty()))
            .verifyComplete();

        assertThat(exchange.getResponse().getHeaders().getVary()).isEmpty();
    }

    private static ReactiveTenantFilter headerResolvingFilter() {

        return new ReactiveTenantFilter(source -> Optional.ofNullable(source.header(TENANT_HEADER)));
    }

    private static ServerWebExchange exchangeWithHeader(final @Nullable String tenant) {

        final MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get(PATH);

        if (tenant != null) {

            request.header(TENANT_HEADER, tenant);
        }
        return MockServerWebExchange.from(request.build());
    }
}
