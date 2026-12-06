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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.federated;

import org.springframework.http.MediaType;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Hands the signed-in page's anti-forgery token to a test, as a rendered page
 * would hand it to its own scripts.
 *
 * <p>
 * The example ships no page of its own, so a test has no other way to read
 * the token its web session was issued — and a test proving a write succeeds
 * with the token has to hold the real one. WebFlux leaves the token on the
 * exchange as a publisher, generated and saved only once it is subscribed to.
 * </p>
 *
 * {@snippet :
 *
 * @Import(CsrfProbeController.class)
 * class SomeFT {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
class CsrfProbeController {

    /**
     * The header the token is sent in and the token, as {@code header:token}.
     *
     * @param  exchange The exchange carrying the token Spring Security issued.
     * @return          The header name and the token.
     */
    // Mapped without the API prefix: the framework prepends it to every application REST controller.
    @GetMapping(value = "/csrf-probe", produces = MediaType.TEXT_PLAIN_VALUE)
    Mono<String> probe(final ServerWebExchange exchange) {

        final Mono<CsrfToken> token = exchange.getRequiredAttribute(CsrfToken.class.getName());

        return token.map(issued -> issued.getHeaderName() + ":" + issued.getToken());
    }
}
