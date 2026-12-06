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

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CookieBearerTokenResolver}.
 *
 * <p>
 * The servlet peer of {@link CookieBearerTokenConverterTest}, asserting the
 * same precedence so the two stacks cannot drift apart.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CookieBearerTokenResolverTest {

    /** Name of the cookie the resolver under test reads. */
    private static final String COOKIE = "access_token";

    /** Token value supplied through the cookie. */
    private static final String COOKIE_TOKEN = "cookie-token";

    /** Token value supplied through the header. */
    private static final String HEADER_TOKEN = "header-token";

    /** The scheme prefix of a bearer header. */
    private static final String BEARER = "Bearer ";

    /** A safe method, on which the cookie is read. */
    private static final String GET = "GET";

    /** The path every request targets. */
    private static final String PATH = "/api/track";

    /** The resolver under test. */
    private final CookieBearerTokenResolver resolver = new CookieBearerTokenResolver(COOKIE);

    @Test
    void shouldResolveTokenWhenOnlyTheCookieIsPresent() {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, PATH);
        request.setCookies(new Cookie(COOKIE, COOKIE_TOKEN));

        assertThat(resolver.resolve(request)).isEqualTo(COOKIE_TOKEN);
    }

    // A cookie is attached by the browser unprompted, so it must never authenticate a change: that is
    // what a forged request would ride on, and it would escape the anti-forgery check a header does.
    @Test
    void shouldIgnoreTheCookieWhenTheMethodChangesState() {

        final MockHttpServletRequest request = new MockHttpServletRequest("POST", PATH);
        request.setCookies(new Cookie(COOKIE, COOKIE_TOKEN));

        assertThat(resolver.resolve(request)).isNull();
    }

    @Test
    void shouldResolveTheHeaderWhenTheMethodChangesState() {

        final MockHttpServletRequest request = new MockHttpServletRequest("DELETE", PATH);
        request.addHeader(HttpHeaders.AUTHORIZATION, BEARER + HEADER_TOKEN);

        assertThat(resolver.resolve(request)).isEqualTo(HEADER_TOKEN);
    }

    @Test
    void shouldPreferTheHeaderWhenBothSourcesArePresent() {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, PATH);
        request.addHeader(HttpHeaders.AUTHORIZATION, BEARER + HEADER_TOKEN);
        request.setCookies(new Cookie(COOKIE, COOKIE_TOKEN));

        assertThat(resolver.resolve(request)).isEqualTo(HEADER_TOKEN);
    }

    @Test
    void shouldResolveNothingWhenNeitherSourceIsPresent() {

        assertThat(resolver.resolve(new MockHttpServletRequest(GET, PATH))).isNull();
    }

    @Test
    void shouldResolveNothingWhenTheCookieIsBlank() {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, PATH);
        request.setCookies(new Cookie(COOKIE, "  "));

        assertThat(resolver.resolve(request)).isNull();
    }

    @Test
    void shouldIgnoreTheCookieCarryingAnotherName() {

        final MockHttpServletRequest request = new MockHttpServletRequest(GET, PATH);
        request.setCookies(new Cookie("session", COOKIE_TOKEN));

        assertThat(resolver.resolve(request)).isNull();
    }
}
