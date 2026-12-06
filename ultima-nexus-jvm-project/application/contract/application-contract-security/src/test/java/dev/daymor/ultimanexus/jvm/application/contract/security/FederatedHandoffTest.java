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

import java.time.Instant;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FederatedHandoff}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedHandoffTest {

    /** The instant the code stops being accepted. */
    private static final Instant EXPIRY = Instant.parse("2026-09-27T10:00:00Z");

    /** The client the code was issued to. */
    private static final String CLIENT = "desktop";

    /** The redirect URI the code was sent to. */
    private static final String REDIRECT = "http://127.0.0.1:53817/callback";

    /** The RFC 7636 Appendix B challenge. */
    private static final String CHALLENGE = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM";

    /** Who the provider vouched for. */
    private static final FederatedIdentity IDENTITY
        = new FederatedIdentity("google", "104397823409128374", null, false, null, Map.of());

    @Test
    void shouldStillAcceptCodeBeforeExpiry() {

        final FederatedHandoff handoff = handoffExpiringAt(EXPIRY);

        assertThat(handoff.isExpiredAt(EXPIRY.minusMillis(1))).isFalse();
    }

    @Test
    void shouldRefuseCodeAtItsExpiryInstant() {

        final FederatedHandoff handoff = handoffExpiringAt(EXPIRY);

        assertThat(handoff.isExpiredAt(EXPIRY)).isTrue();
    }

    @Test
    void shouldRejectBlankClient() {

        assertThatThrownBy(
            () -> new FederatedHandoff(IDENTITY, FederatedIntent.SIGN_IN, " ", REDIRECT, CHALLENGE, EXPIRY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("clientId");
    }

    @Test
    void shouldRejectBlankChallenge() {

        assertThatThrownBy(() -> new FederatedHandoff(IDENTITY, FederatedIntent.SIGN_IN, CLIENT, REDIRECT, "", EXPIRY))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("codeChallenge");
    }

    /**
     * A sign-in hand-off expiring at the given instant.
     *
     * @param  expiry When the code stops being accepted.
     * @return        The hand-off.
     */
    private static FederatedHandoff handoffExpiringAt(final Instant expiry) {

        return new FederatedHandoff(IDENTITY, FederatedIntent.SIGN_IN, CLIENT, REDIRECT, CHALLENGE, expiry);
    }
}
