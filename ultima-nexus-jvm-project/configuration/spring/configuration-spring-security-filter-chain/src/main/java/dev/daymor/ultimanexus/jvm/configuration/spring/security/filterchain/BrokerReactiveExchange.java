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

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.util.MultiValueMap;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

/**
 * The reactive side of reading broker requests and writing their answers,
 * shared by the broker's web filters and its login handler — the peer of
 * {@link BrokerServletExchange}.
 *
 * <p>
 * Every answer is marked {@code Cache-Control: no-store}, since each carries
 * or refuses a one-time code or a credential (RFC 6749 §5.1).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BrokerReactiveExchange {

    /** Forbids caching the answer. */
    private static final String NO_STORE = "no-store";

    /** The pre-HTTP/1.1 peer of {@link #NO_STORE}, which RFC 6749 §5.1 also asks for. */
    private static final String NO_CACHE = "no-cache";

    private BrokerReactiveExchange() {

        // Not instantiable
    }

    /**
     * Parameters as the protocol reads them.
     *
     * @param  values The query or form parameters.
     * @return        The parameters.
     */
    static FederatedBrokerProtocol.Parameters parametersOf(final MultiValueMap<String, String> values) {

        return name -> List.copyOf(values.getOrDefault(name, List.of()));
    }

    /**
     * Whether the request carries a form body, as a redemption must.
     *
     * @param  exchange The exchange.
     * @return          {@code true} for {@code application/x-www-form-urlencoded}.
     */
    static boolean isForm(final ServerWebExchange exchange) {

        final MediaType contentType = exchange.getRequest().getHeaders().getContentType();

        return contentType != null && MediaType.APPLICATION_FORM_URLENCODED.isCompatibleWith(contentType);
    }

    /**
     * Answers with the response a decided value calls for, or with the
     * fallback when nothing was decided.
     *
     * <p>
     * The answer is chosen before anything is written. Writing a response
     * completes empty, so a fallback attached with {@code switchIfEmpty}
     * after the write would run after every successful answer too — and
     * overwrite it, or fail on headers already sent.
     * </p>
     *
     * @param  <T>       The decided value's type.
     * @param  decided   The value that decides the answer, or empty.
     * @param  respond   Writes the answer for a decided value.
     * @param  otherwise Writes the answer when nothing was decided.
     * @return           Completion once exactly one answer is written.
     */
    static <T> Mono<Void> answer(
        final Mono<T> decided, final Function<T, Mono<Void>> respond, final Supplier<Mono<Void>> otherwise) {

        return decided.map(value -> Mono.defer(() -> respond.apply(value)))
            .defaultIfEmpty(Mono.defer(otherwise))
            .flatMap(Function.identity());
    }

    /**
     * Answers with a status and no body.
     *
     * @param  exchange The exchange.
     * @param  status   The status.
     * @return          Completion once answered.
     */
    static Mono<Void> status(final ServerWebExchange exchange, final HttpStatus status) {

        final ServerHttpResponse response = noStore(exchange);
        response.setStatusCode(status);

        return response.setComplete();
    }

    /**
     * Answers with a redirect.
     *
     * @param  exchange The exchange.
     * @param  location Where the browser is sent.
     * @return          Completion once answered.
     */
    static Mono<Void> redirect(final ServerWebExchange exchange, final URI location) {

        final ServerHttpResponse response = noStore(exchange);
        response.setStatusCode(HttpStatus.FOUND);
        response.getHeaders().setLocation(location);

        return response.setComplete();
    }

    /**
     * Answers with a JSON document.
     *
     * @param  exchange The exchange.
     * @param  status   The status.
     * @param  json     The document.
     * @return          Completion once written.
     */
    static Mono<Void> json(final ServerWebExchange exchange, final HttpStatus status, final String json) {

        final ServerHttpResponse response = noStore(exchange);
        response.setStatusCode(status);
        response.getHeaders().set(HttpHeaders.CONTENT_TYPE, FederatedTokenResponse.CONTENT_TYPE);

        return response
            .writeWith(Mono.fromSupplier(() -> response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8))));
    }

    /**
     * Answers a redemption with the credential: its cookies as
     * {@code Set-Cookie} headers, and the token response as the body.
     *
     * @param  exchange   The exchange.
     * @param  credential The credential.
     * @return            Completion once written.
     */
    static Mono<Void> credential(final ServerWebExchange exchange, final FederatedCredential credential) {

        for (final FederatedCookie cookie: credential.cookies()) {

            exchange.getResponse().addCookie(FederatedResponseCookies.of(cookie));
        }

        return json(exchange, HttpStatus.OK, FederatedTokenResponse.of(credential));
    }

    /**
     * Forbids caching the answer.
     *
     * @param  exchange The exchange.
     * @return          Its response.
     */
    private static ServerHttpResponse noStore(final ServerWebExchange exchange) {

        final ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().set(HttpHeaders.CACHE_CONTROL, NO_STORE);
        response.getHeaders().set(HttpHeaders.PRAGMA, NO_CACHE);

        return response;
    }
}
