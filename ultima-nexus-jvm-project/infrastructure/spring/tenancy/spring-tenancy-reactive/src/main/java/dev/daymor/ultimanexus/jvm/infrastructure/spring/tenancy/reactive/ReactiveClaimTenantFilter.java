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

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TokenTenant;

/**
 * Binds the tenant named by the authenticated caller's validated token into the Reactor context for the rest of
 * a reactive request.
 *
 * <p>
 * The reactive peer of the servlet claim tenant filter, applying the same {@link TokenTenant} rule: an anonymous
 * request runs with no tenant, a caller whose token names none is refused with {@code 403}
 * ({@code tenant_claim_required}), a tenant header that disagrees with the token is refused with {@code 403}
 * ({@code tenant_mismatch}), and otherwise the token's tenant is bound. The tenant is never taken from a header.
 * </p>
 *
 * <p>
 * It belongs inside Spring Security's web filter chain, after the authentication filters: the chain writes the
 * authenticated security context into the Reactor context of the filters after them, which is where
 * {@link CallerClaims} reads it. Ahead of them the filter would see nobody.
 * </p>
 *
 * {@snippet :
 *
 * WebFilter filter = new ReactiveClaimTenantFilter(callerClaims, "tenant_id", "X-Tenant-Id");
 * }
 *
 * @author Malcolm Rozé
 * @see    TokenTenant
 * @since  0.9.0
 */
public class ReactiveClaimTenantFilter implements WebFilter {

    /** The authenticated caller's claims. */
    private final CallerClaims callerClaims;

    /** The claim naming the tenant. */
    private final String claimName;

    /** The header a caller may name a tenant in; it must agree with the token. */
    private final String headerName;

    /**
     * Creates the filter.
     *
     * @param callerClaims the authenticated caller's claims.
     * @param claimName    the claim naming the tenant.
     * @param headerName   the header a caller may name a tenant in.
     */
    public ReactiveClaimTenantFilter(final CallerClaims callerClaims, final String claimName, final String headerName) {

        this.callerClaims = Objects.requireNonNull(callerClaims, "callerClaims");
        this.claimName = Objects.requireNonNull(claimName, "claimName");
        this.headerName = Objects.requireNonNull(headerName, "headerName");
    }

    @Override
    public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {

        exchange.getResponse().getHeaders().add(HttpHeaders.VARY, headerName);
        final String claimedTenant = exchange.getRequest().getHeaders().getFirst(headerName);

        return callerClaims.current()
            .map(claims -> TokenTenant.resolve(claims, claimName, claimedTenant))
            .defaultIfEmpty(TokenTenant.ANONYMOUS)
            .flatMap(tenant -> switch (tenant) {

                case final TokenTenant.Refused refused -> refuse(exchange.getResponse(), refused);
                case final TokenTenant.Bound bound -> chain.filter(exchange)
                    .contextWrite(context -> context.put(TenantThreadLocalAccessor.CONTEXT_KEY, bound.tenant()));
                case final TokenTenant.Anonymous ignored -> chain.filter(exchange);
            });
    }

    private static Mono<Void> refuse(final ServerHttpResponse response, final TokenTenant.Refused refused) {

        final byte[] body = refused.problemDocument().getBytes(StandardCharsets.UTF_8);
        final DataBuffer buffer = response.bufferFactory().wrap(body);

        response.setStatusCode(HttpStatus.FORBIDDEN);
        response.getHeaders().setContentType(MediaType.parseMediaType(TokenTenant.Refused.MEDIA_TYPE));
        response.getHeaders().setContentLength(body.length);
        return response.writeWith(Mono.just(buffer));
    }
}
