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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedCredential}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedCredentialTest {

    /** The access token every probe issues. */
    private static final String TOKEN = "access-token";

    /** A standard parameter's name, which an extra parameter may not reuse. */
    private static final String ACCESS_TOKEN = "access_token";

    /** The first extra parameter. */
    private static final String SCOPE = "scope";

    /** The second extra parameter. */
    private static final String ACCOUNT = "account";

    /** A lifetime every probe accepts. */
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    /** The name of a cookie the credential sets. */
    private static final String COOKIE = "media";

    @Test
    void shouldIssueBearerTokenWhenBuiltAsBearer() {

        final FederatedCredential credential = FederatedCredential.bearer(TOKEN, LIFETIME);

        assertThat(credential.tokenType()).isEqualTo(FederatedCredential.BEARER);
    }

    @Test
    void shouldRejectExtraParameterReusingStandardName() {

        final Map<String, String> extra = Map.of(ACCESS_TOKEN, "other");

        assertThatThrownBy(
            () -> new FederatedCredential(TOKEN, FederatedCredential.BEARER, LIFETIME, null, extra, List.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(ACCESS_TOKEN);
    }

    @Test
    void shouldRejectNonPositiveLifetime() {

        assertThatThrownBy(() -> FederatedCredential.bearer(TOKEN, Duration.ZERO))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectBlankAccessToken() {

        assertThatThrownBy(() -> FederatedCredential.bearer(" ", LIFETIME))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldKeepExtraParametersInInsertionOrder() {

        final Map<String, String> extra = new LinkedHashMap<>();
        extra.put(SCOPE, "notes");
        extra.put(ACCOUNT, "42");

        final FederatedCredential credential
            = new FederatedCredential(TOKEN, FederatedCredential.BEARER, LIFETIME, null, extra, List.of());

        assertThat(credential.additionalParameters().keySet()).containsExactly(SCOPE, ACCOUNT);
    }

    @Test
    void shouldAddCookiesInOrderAndKeepTheRestOfTheCredential() {

        final FederatedCookie media = FederatedCookie.of(COOKIE, "v1", LIFETIME).withPath("/api/media");
        final FederatedCookie hint = FederatedCookie.of("hint", "v2", null);

        final FederatedCredential credential
            = FederatedCredential.bearer(TOKEN, LIFETIME).withRefreshToken("r").withCookie(media).withCookie(hint);

        assertThat(credential.cookies()).containsExactly(media, hint);
        assertThat(credential.refreshToken()).isEqualTo("r");
        assertThat(credential.accessToken()).isEqualTo(TOKEN);
    }

    @Test
    void shouldRejectTwoCookiesAddressingTheSameStoredCookie() {

        final FederatedCredential credential
            = FederatedCredential.bearer(TOKEN, LIFETIME).withCookie(FederatedCookie.of(COOKIE, "v1", LIFETIME));

        assertThatThrownBy(() -> credential.withCookie(FederatedCookie.of(COOKIE, "v2", LIFETIME)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(COOKIE);
    }

    @Test
    void shouldAcceptTheSameNameUnderAnotherPath() {

        final FederatedCredential credential = FederatedCredential.bearer(TOKEN, LIFETIME)
            .withCookie(FederatedCookie.of(COOKIE, "v1", LIFETIME))
            .withCookie(FederatedCookie.of(COOKIE, "v2", LIFETIME).withPath("/api"));

        assertThat(credential.cookies()).hasSize(2);
    }
}
