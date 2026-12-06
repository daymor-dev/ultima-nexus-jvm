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

import java.time.Duration;

import org.springframework.http.ResponseCookie;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;

/**
 * Writes the cookies a federated credential carries as Spring response cookies, one definition for the servlet
 * and the reactive broker alike.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedResponseCookies {

    private FederatedResponseCookies() {

        // Not instantiable
    }

    /**
     * The response cookie a federated cookie is set as.
     *
     * @param  cookie The federated cookie.
     * @return        The response cookie, a session cookie when no lifetime is stated.
     */
    static ResponseCookie of(final FederatedCookie cookie) {

        final ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(cookie.name(), cookie.value())
            .path(cookie.path())
            .secure(true)
            .httpOnly(cookie.httpOnly())
            .sameSite(cookie.sameSite().attributeValue());
        final Duration maxAge = cookie.maxAge();

        if (maxAge != null) {

            builder.maxAge(maxAge);
        }

        if (cookie.domain() != null) {

            builder.domain(cookie.domain());
        }

        return builder.build();
    }
}
