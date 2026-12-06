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

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveClaimTenantFilter}: the tenant comes from the authenticated caller's token, never
 * from a header, a token naming none or a header disagreeing with it is refused, and the filter runs after Spring
 * Security's chain.
 *
 * @author Malcolm Rozé
 */
class ReactiveClaimTenantFilterTest {

    /** The tenant header. */
    private static final String HEADER = "X-Tenant-Id";

    /** The tenant claim. */
    private static final String CLAIM = "tenant_id";

    /** The token's tenant. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    @Test
    void shouldBindTokenTenantIntoReactorContext() {

        final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.empty());
        final WebFilterChain chain = exchange -> Mono.deferContextual(context -> {

            seen.set(context.getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY));
            return Mono.empty();
        });

        StepVerifier.create(filter(Mono.just(Map.of(CLAIM, ACME))).filter(exchange(ACME), chain)).verifyComplete();

        assertThat(seen.get()).contains(ACME);
    }

    @Test
    void shouldBindNothingWhenNobodyIsAuthenticated() {

        final AtomicReference<Optional<Object>> seen = new AtomicReference<>(Optional.of("sentinel"));
        final WebFilterChain chain = exchange -> Mono.deferContextual(context -> {

            seen.set(context.getOrEmpty(TenantThreadLocalAccessor.CONTEXT_KEY));
            return Mono.empty();
        });

        StepVerifier.create(filter(Mono.empty()).filter(exchange(GLOBEX), chain)).verifyComplete();

        assertThat(seen.get()).isEmpty();
    }

    @Test
    void shouldRefuseCallerWhoseTokenNamesNoTenant() {

        final MockServerWebExchange exchange = exchange(ACME);
        final AtomicBoolean ran = new AtomicBoolean();

        StepVerifier.create(filter(Mono.just(Map.of("sub", "alice"))).filter(exchange, ignored -> {

            ran.set(true);
            return Mono.empty();
        })).verifyComplete();

        assertThat(ran).isFalse();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains(TokenTenant.TENANT_CLAIM_REQUIRED);
    }

    @Test
    void shouldRefuseHeaderThatDisagreesWithToken() {

        final MockServerWebExchange exchange = exchange(GLOBEX);

        StepVerifier.create(filter(Mono.just(Map.of(CLAIM, ACME))).filter(exchange, ignored -> Mono.empty()))
            .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getHeaders().getContentType()).hasToString(TokenTenant.Refused.MEDIA_TYPE);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains(TokenTenant.TENANT_MISMATCH);
    }

    @Test
    void shouldVaryReplyOnTenantHeader() {

        final MockServerWebExchange exchange = exchange(null);

        StepVerifier.create(filter(Mono.just(Map.of(CLAIM, ACME))).filter(exchange, ignored -> Mono.empty()))
            .verifyComplete();

        assertThat(exchange.getResponse().getHeaders().getVary()).containsExactly(HEADER);
    }

    private static ReactiveClaimTenantFilter filter(final Mono<Map<String, Object>> claims) {

        return new ReactiveClaimTenantFilter(() -> claims, CLAIM, HEADER);
    }

    private static MockServerWebExchange exchange(final @Nullable String tenantHeader) {

        final MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/orders");

        if (tenantHeader != null) {

            request.header(HEADER, tenantHeader);
        }
        return MockServerWebExchange.from(request.build());
    }
}
