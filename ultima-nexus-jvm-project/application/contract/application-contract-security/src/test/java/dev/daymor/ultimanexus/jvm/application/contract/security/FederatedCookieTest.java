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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedCookie}: its strict defaults and the RFC 6265bis rules it holds a cookie to.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedCookieTest {

    /** A cookie's lifetime. */
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    /** A cookie's name. */
    private static final String NAME = "media";

    /** A cookie's value. */
    private static final String VALUE = "abc";

    /** A narrower path than the whole site. */
    private static final String API_PATH = "/api";

    /** A domain the cookie may be widened to. */
    private static final String DOMAIN = "example.com";

    @Test
    void shouldStartFromTheStrictestAttributes() {

        final FederatedCookie cookie = FederatedCookie.of(NAME, VALUE, LIFETIME);

        assertThat(cookie.httpOnly()).isTrue();
        assertThat(cookie.sameSite()).isEqualTo(FederatedCookie.SameSite.STRICT);
        assertThat(cookie.path()).isEqualTo("/");
        assertThat(cookie.domain()).isNull();
    }

    @Test
    void shouldSpellSameSiteAsTheHeaderDoes() {

        assertThat(FederatedCookie.SameSite.STRICT.attributeValue()).isEqualTo("Strict");
        assertThat(FederatedCookie.SameSite.LAX.attributeValue()).isEqualTo("Lax");
        assertThat(FederatedCookie.SameSite.NONE.attributeValue()).isEqualTo("None");
    }

    @Test
    void shouldAcceptEmptyValueAndZeroLifetimeToClearCookie() {

        final FederatedCookie cleared = FederatedCookie.of(NAME, "", Duration.ZERO);

        assertThat(cleared.value()).isEmpty();
        assertThat(cleared.maxAge()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "a b", "a;b", "a=b", "a,b", "café"
    })
    void shouldRejectNameThatIsNotToken(final String name) {

        assertThatThrownBy(() -> FederatedCookie.of(name, VALUE, LIFETIME))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "a b", "a;b", "a,b", "a\"b", "a\\b", "a\nb"
    })
    void shouldRejectValueOutsideCookieOctets(final String value) {

        assertThatThrownBy(() -> FederatedCookie.of(NAME, value, LIFETIME))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNegativeLifetime() {

        assertThatThrownBy(() -> FederatedCookie.of(NAME, VALUE, Duration.ofSeconds(-1)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "api", "/a;b"
    })
    void shouldRejectMalformedPath(final String path) {

        final FederatedCookie cookie = FederatedCookie.of(NAME, VALUE, LIFETIME);

        assertThatThrownBy(() -> cookie.withPath(path)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        ".example.com", "example..com", "exa mple.com", "example.com."
    })
    void shouldRejectDomainThatIsNotHostName(final String domain) {

        final FederatedCookie cookie = FederatedCookie.of(NAME, VALUE, LIFETIME);

        assertThatThrownBy(() -> cookie.withDomain(domain)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldHoldHostPrefixToItsRules() {

        final FederatedCookie host = FederatedCookie.of("__Host-media", VALUE, LIFETIME);

        assertThatThrownBy(() -> host.withPath(API_PATH)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> host.withDomain(DOMAIN)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldTellCookiesAddressingOneStoredCookie() {

        final FederatedCookie cookie = FederatedCookie.of(NAME, VALUE, LIFETIME);

        assertThat(cookie.addressesSameAs(FederatedCookie.of(NAME, "other", null))).isTrue();
        assertThat(cookie.addressesSameAs(cookie.withPath(API_PATH))).isFalse();
        assertThat(cookie.addressesSameAs(cookie.withDomain(DOMAIN))).isFalse();
    }
}
