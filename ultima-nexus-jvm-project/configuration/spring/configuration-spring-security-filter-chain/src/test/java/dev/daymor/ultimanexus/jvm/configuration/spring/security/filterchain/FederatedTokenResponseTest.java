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
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedTokenResponse}: the RFC 6749 response
 * shapes, and escaping of whatever an application's hook put in them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedTokenResponseTest {

    /** The access token the plain probes issue. */
    private static final String TOKEN = "abc";

    /** The lifetime every probe states. */
    private static final Duration LIFETIME = Duration.ofMinutes(15);

    @Test
    void shouldWriteBearerTokenResponse() {

        final String json = FederatedTokenResponse.of(FederatedCredential.bearer(TOKEN, LIFETIME));

        assertThat(json).isEqualTo("{\"access_token\":\"abc\",\"token_type\":\"Bearer\",\"expires_in\":900}");
    }

    @Test
    void shouldWriteRefreshTokenAndExtraParameters() {

        final FederatedCredential credential = new FederatedCredential(TOKEN, FederatedCredential.BEARER, null, "def",
            Map.of("scope", "notes"), List.of());

        assertThat(FederatedTokenResponse.of(credential)).isEqualTo(
            "{\"access_token\":\"abc\",\"token_type\":\"Bearer\",\"refresh_token\":\"def\"," + "\"scope\":\"notes\"}");
    }

    @Test
    void shouldEscapeQuotesBackslashesAndControlCharacters() {

        final FederatedCredential credential = FederatedCredential.bearer("a\"b\\c\nd", LIFETIME);

        assertThat(FederatedTokenResponse.of(credential)).startsWith("{\"access_token\":\"a\\\"b\\\\c\\u000ad\"");
    }

    @Test
    void shouldWriteErrorResponse() {

        assertThat(FederatedTokenResponse.error(FederatedBrokerProtocol.INVALID_GRANT))
            .isEqualTo("{\"error\":\"invalid_grant\"}");
    }
}
