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

package dev.daymor.ultimanexus.jvm.application.contract.client;

/**
 * A cross-cutting interceptor a {@link ClientTransport} runs around each
 * request.
 *
 * <p>
 * Middleware is where a caller adds concerns that every generated client call
 * shares without touching the generated code: injecting a bearer token or API
 * key, stamping an API-version header, propagating a trace or correlation id,
 * or logging. Each middleware receives the outgoing {@link ClientRequest} and a
 * {@code chain} it must invoke to proceed; it may rewrite the request before
 * calling the chain and inspect or rewrite the returned {@link ClientResponse}
 * after. The framework's transports run the ordered middleware list before
 * issuing the request, so this is the neutral analogue of Spring's request
 * interceptors and Apple {@code ClientMiddleware} — vendor-neutral, so it works
 * under the Spring transport and the JDK transport alike.
 * </p>
 *
 * {@snippet :
 *
 * ClientMiddleware auth = (request, chain) -> {
 *
 *     ClientRequest authorized = request.toBuilder().header("Authorization", "Bearer " + token).build();
 *     return chain.send(authorized);
 * };
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientTransport
 * @since  0.9.0
 */
@FunctionalInterface
public interface ClientMiddleware {

    /**
     * Intercepts a request, optionally rewriting it, and proceeds through
     * the {@code chain}.
     *
     * @param  request the outgoing request, never {@code null}.
     * @param  chain   the next stage to invoke to proceed, never
     *                 {@code null}.
     * @return         the response, never {@code null}.
     */
    ClientResponse intercept(ClientRequest request, ClientTransport chain);
}
