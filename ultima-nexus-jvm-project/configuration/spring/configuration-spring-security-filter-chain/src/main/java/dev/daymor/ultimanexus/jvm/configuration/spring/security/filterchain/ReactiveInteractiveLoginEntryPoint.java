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

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationEntryPoint;
import org.springframework.web.server.ServerWebExchange;

/**
 * Answers a browser and an API client differently when either has to sign in,
 * on a WebFlux application.
 *
 * <p>
 * The reactive peer of {@link InteractiveLoginEntryPoints}, kept apart from it
 * because that class installs servlet matchers, and a WebFlux application has no
 * servlet API to load them from. The distinction is the same: anything
 * presenting an {@code Authorization} header, or asking for something other than
 * HTML, is treated as an API client and answered {@code 401}; a browser
 * navigation is redirected to sign in.
 * </p>
 *
 * {@snippet :
 *
 * ServerAuthenticationEntryPoint entryPoint = ReactiveInteractiveLoginEntryPoint.of(loginPath);
 * http.exceptionHandling(handling -> handling.authenticationEntryPoint(entryPoint));
 * }
 *
 * @author Malcolm Rozé
 * @see    InteractiveLoginRequirement
 * @since  0.9.0
 */
public final class ReactiveInteractiveLoginEntryPoint {

    private ReactiveInteractiveLoginEntryPoint() {

        // Not instantiable
    }

    /**
     * The entry point: a browser is redirected to sign in, anything else is
     * answered {@code 401}.
     *
     * @param  loginPath Where an unauthenticated browser is sent to sign in.
     * @return           The reactive entry point.
     */
    public static ServerAuthenticationEntryPoint of(final String loginPath) {

        final ServerAuthenticationEntryPoint apiAnswer = new ReactiveProblemResponses();
        final ServerAuthenticationEntryPoint browserAnswer = new RedirectServerAuthenticationEntryPoint(loginPath);

        return (exchange, exception) -> {

            if (wantsHtml(exchange)) {

                return browserAnswer.commence(exchange, exception);
            }

            return apiAnswer.commence(exchange, exception);
        };
    }

    /**
     * Whether an accepted type names HTML rather than merely tolerating it.
     *
     * @param  accepted One entry of the {@code Accept} header.
     * @return          Whether it is an explicit HTML acceptance.
     */
    private static boolean isExplicitlyHtml(final MediaType accepted) {

        return !accepted.equals(MediaType.ALL) && accepted.isCompatibleWith(MediaType.TEXT_HTML);
    }

    /**
     * Whether the exchange looks like a browser navigation rather than an API
     * call.
     *
     * @param  exchange The current exchange.
     * @return          Whether an HTML redirect is the right answer.
     */
    private static boolean wantsHtml(final ServerWebExchange exchange) {

        // `MediaType.ALL` is excluded deliberately: a client accepting anything has said nothing about
        // being a browser, and `isCompatibleWith` would match it.
        return !exchange.getRequest().getHeaders().containsHeader(HttpHeaders.AUTHORIZATION)
            && exchange.getRequest()
                .getHeaders()
                .getAccept()
                .stream()
                .anyMatch(ReactiveInteractiveLoginEntryPoint::isExplicitlyHtml);
    }
}
