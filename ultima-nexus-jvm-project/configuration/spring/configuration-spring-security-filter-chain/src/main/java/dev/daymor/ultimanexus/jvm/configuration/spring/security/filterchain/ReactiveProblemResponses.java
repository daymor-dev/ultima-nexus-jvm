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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.jspecify.annotations.Nullable;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Answers an exchange the reactive chain refused with the framework's problem
 * body: {@code 401} without a credential, {@code 403} to a caller lacking the
 * role.
 *
 * @author Malcolm Rozé
 * @see    ChainProblems
 * @since  0.9.0
 */
final class ReactiveProblemResponses implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

    /**
     * Installs the refusal answers on the chain: the problem body for a machine
     * client, a redirect to the sign-in page for a browser when the chain carries
     * an interactive sign-in.
     *
     * <p>
     * A browser sent 401 shows an error instead of the provider's form; an API keeps 401 so a machine client is told
     * to authenticate rather than handed HTML.
     * </p>
     *
     * @param http        The reactive Spring Security DSL builder.
     * @param interactive The interactive sign-in the chain carries, or {@code null}.
     */
    static void install(final ServerHttpSecurity http, final @Nullable InteractiveLoginRequirement interactive) {

        final ReactiveProblemResponses problems = new ReactiveProblemResponses();

        if (interactive == null) {

            http.exceptionHandling(
                handling -> handling.authenticationEntryPoint(problems).accessDeniedHandler(problems));
        } else {

            http.exceptionHandling(handling -> handling
                .authenticationEntryPoint(ReactiveInteractiveLoginEntryPoint.of(interactive.loginPath()))
                .accessDeniedHandler(problems));
        }
    }

    @Override
    public Mono<Void> commence(final ServerWebExchange exchange, final AuthenticationException exception) {

        return write(exchange, HttpStatus.UNAUTHORIZED, ChainProblems.authenticationRequired());
    }

    @Override
    public Mono<Void> handle(final ServerWebExchange exchange, final AccessDeniedException denied) {

        return write(exchange, HttpStatus.FORBIDDEN, ChainProblems.accessDenied());
    }

    private static Mono<Void> write(final ServerWebExchange exchange, final HttpStatus status, final byte[] body) {

        final ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);

        final DataBuffer buffer = response.bufferFactory().wrap(body);

        return response.writeWith(Mono.just(buffer));
    }
}
