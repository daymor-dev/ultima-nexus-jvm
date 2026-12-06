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

import java.io.IOException;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.server.MockServerWebExchange;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCookie;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedResponseCookies} and the redemption answers that write a credential's
 * cookies, on the servlet and the reactive stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedResponseCookiesTest {

    /** The cookies' lifetime. */
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    /** The media cookie's name. */
    private static final String MEDIA_NAME = "media";

    /** The media cookie's value. */
    private static final String MEDIA_VALUE = "abc";

    /** The access token the credential carries. */
    private static final String TOKEN = "t";

    /** A domain the cookie is widened to. */
    private static final String DOMAIN = "example.com";

    /** The media cookie's path. */
    private static final String MEDIA_PATH = "/api/media";

    /** A cookie scoped to part of the API. */
    private static final FederatedCookie MEDIA
        = FederatedCookie.of(MEDIA_NAME, MEDIA_VALUE, LIFETIME).withPath(MEDIA_PATH);

    /** A session cookie. */
    private static final FederatedCookie HINT = FederatedCookie.of("hint", "v", null);

    /** What every broker answer forbids. */
    private static final String NO_STORE = "no-store";

    @Test
    void shouldWriteEveryAttribute() {

        final ResponseCookie cookie
            = FederatedResponseCookies.of(MEDIA.withDomain(DOMAIN).withSameSite(FederatedCookie.SameSite.LAX));

        assertThat(cookie.getName()).isEqualTo(MEDIA_NAME);
        assertThat(cookie.getValue()).isEqualTo(MEDIA_VALUE);
        assertThat(cookie.getPath()).isEqualTo(MEDIA_PATH);
        assertThat(cookie.getDomain()).isEqualTo(DOMAIN);
        assertThat(cookie.getMaxAge()).isEqualTo(LIFETIME);
        assertThat(cookie.isSecure()).isTrue();
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Lax");
    }

    @Test
    void shouldWriteSessionCookieWhenNoLifetimeIsStated() {

        final ResponseCookie cookie = FederatedResponseCookies.of(HINT);

        assertThat(cookie.getMaxAge()).isEqualTo(Duration.ofSeconds(-1));
        assertThat(cookie.toString()).doesNotContain("Max-Age").doesNotContain("Expires");
    }

    @Test
    void shouldSetTheCredentialsCookiesOnTheServletTokenResponse() throws IOException {

        final MockHttpServletResponse response = new MockHttpServletResponse();

        BrokerServletExchange.credential(response,
            FederatedCredential.bearer(TOKEN, LIFETIME).withCookie(MEDIA).withCookie(HINT));

        assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE)).hasSize(2);
        assertThat(response.getHeaders(HttpHeaders.SET_COOKIE).getFirst())
            .startsWith(MEDIA_NAME + "=" + MEDIA_VALUE + "; Path=" + MEDIA_PATH);
        assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
        assertThat(response.getContentAsString()).contains("\"access_token\":\"" + TOKEN + "\"");
    }

    @Test
    void shouldSetTheCredentialsCookiesOnTheReactiveTokenResponse() {

        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.post(FederatedBrokerPaths.TOKEN));

        BrokerReactiveExchange.credential(exchange, FederatedCredential.bearer(TOKEN, LIFETIME).withCookie(MEDIA))
            .block();

        assertThat(exchange.getResponse().getCookies().getFirst(MEDIA_NAME)).isNotNull()
            .extracting(ResponseCookie::getPath)
            .isEqualTo(MEDIA_PATH);
        assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.CACHE_CONTROL)).isEqualTo(NO_STORE);
    }
}
