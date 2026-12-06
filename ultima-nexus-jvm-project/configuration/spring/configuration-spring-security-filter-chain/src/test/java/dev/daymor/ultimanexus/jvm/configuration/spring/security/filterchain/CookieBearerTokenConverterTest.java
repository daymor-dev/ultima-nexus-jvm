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

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ServerWebExchange;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CookieBearerTokenConverter}.
 *
 * <p>
 * The precedence assertion is the one that matters: a client able to send a
 * header must be unaffected by a stale cookie sitting in the same browser.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CookieBearerTokenConverterTest {

    /** Name of the cookie the converter under test reads. */
    private static final String COOKIE_NAME = "access_token";

    /** Token value supplied through the cookie. */
    private static final String COOKIE_TOKEN = "cookie-token";

    /** Token value supplied through the header. */
    private static final String HEADER_TOKEN = "header-token";

    /** Path the probed requests are issued against. */
    private static final String PATH = "/api/track";

    /** The converter under test. */
    private final CookieBearerTokenConverter converter = new CookieBearerTokenConverter(COOKIE_NAME);

    @Test
    void shouldResolveTokenWhenOnlyTheCookieIsPresent() {

        final ServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(PATH).cookie(cookie(COOKIE_NAME, COOKIE_TOKEN)));

        final Authentication authentication = converter.convert(exchange).block();

        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(COOKIE_TOKEN);
    }

    // See the servlet peer: a cookie must never authenticate a change.
    @Test
    void shouldIgnoreTheCookieWhenTheMethodChangesState() {

        final ServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.post(PATH).cookie(cookie(COOKIE_NAME, COOKIE_TOKEN)));

        assertThat(converter.convert(exchange).block()).isNull();
    }

    @Test
    void shouldPreferTheHeaderWhenBothSourcesArePresent() {

        final ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(PATH)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + HEADER_TOKEN)
            .cookie(cookie(COOKIE_NAME, COOKIE_TOKEN)));

        final Authentication authentication = converter.convert(exchange).block();

        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(HEADER_TOKEN);
    }

    @Test
    void shouldResolveNothingWhenNeitherSourceIsPresent() {

        final ServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(PATH));

        assertThat(converter.convert(exchange).block()).isNull();
    }

    @Test
    void shouldResolveNothingWhenTheCookieIsBlank() {

        final ServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(PATH).cookie(cookie(COOKIE_NAME, "  ")));

        assertThat(converter.convert(exchange).block()).isNull();
    }

    @Test
    void shouldIgnoreTheCookieCarryingAnotherName() {

        final ServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(PATH).cookie(cookie("session", COOKIE_TOKEN)));

        assertThat(converter.convert(exchange).block()).isNull();
    }

    /**
     * Builds a request cookie.
     *
     * @param  name  The cookie name.
     * @param  value The cookie value.
     * @return       The cookie.
     */
    private static HttpCookie cookie(final String name, final String value) {

        return new HttpCookie(name, value);
    }
}
