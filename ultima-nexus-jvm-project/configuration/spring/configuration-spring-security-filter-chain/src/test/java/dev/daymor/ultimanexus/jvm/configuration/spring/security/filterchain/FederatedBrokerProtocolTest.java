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

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedBrokerProtocol}: which start requests are
 * refused outright, which are reported to the client, and which redemptions a
 * kept hand-off answers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerProtocolTest {

    /** A code presented for redemption; its shape does not matter to the rules under test. */
    private static final String CODE = "presented-code";

    /** A registration the application does not have. */
    private static final String UNKNOWN_PROVIDER = "unknown";

    /** The registered redirect URIs. */
    private final FederatedRedirectPolicy policy = new FederatedRedirectPolicy(FederatedBrokerFixtures.properties());

    @Test
    void shouldAcceptWellFormedStart() {

        final FederatedBrokerProtocol.Start decision
            = start(FederatedLoginFixtures.GOOGLE, FederatedBrokerFixtures.startParameters());

        assertThat(decision)
            .isEqualTo(new FederatedBrokerProtocol.Start.Accepted(FederatedBrokerFixtures.desktopRequest()));
    }

    @Test
    void shouldRefuseWithoutRedirectWhenRedirectIsNotRegistered() {

        final Map<String, String> values = FederatedBrokerFixtures.startParameters();
        values.put(FederatedBrokerProtocol.REDIRECT_URI, "https://attacker.example/steal");

        assertThat(start(FederatedLoginFixtures.GOOGLE, values))
            .isInstanceOf(FederatedBrokerProtocol.Start.Refused.class);
    }

    @Test
    void shouldReportInvalidRequestToClientWhenChallengeIsPlain() {

        final Map<String, String> values = FederatedBrokerFixtures.startParameters();
        values.put(FederatedBrokerProtocol.CODE_CHALLENGE_METHOD, "plain");

        assertThat(start(FederatedLoginFixtures.GOOGLE, values)).isEqualTo(new FederatedBrokerProtocol.Start.Declined(
            FederatedBrokerFixtures.desktopRequest().errorRedirect(FederatedBrokerProtocol.INVALID_REQUEST)));
    }

    @Test
    void shouldReportInvalidRequestToClientWhenProviderIsUnknown() {

        assertThat(start(UNKNOWN_PROVIDER, FederatedBrokerFixtures.startParameters()))
            .isInstanceOf(FederatedBrokerProtocol.Start.Declined.class);
    }

    @Test
    void shouldReportInvalidRequestWhenConnectIsAskedButNotOffered() {

        final Map<String, String> values = FederatedBrokerFixtures.startParameters();
        values.put(FederatedBrokerProtocol.INTENT, FederatedBrokerProtocol.CONNECT);

        assertThat(start(FederatedLoginFixtures.GOOGLE, values))
            .isInstanceOf(FederatedBrokerProtocol.Start.Declined.class);
    }

    @Test
    void shouldRefuseRedemptionWithOtherGrantType() {

        final Map<String, String> values = redemptionParameters();
        values.put(FederatedBrokerProtocol.GRANT_TYPE, "password");

        assertThat(FederatedBrokerProtocol.redemption(FederatedBrokerFixtures.parameters(values)))
            .isEqualTo(new FederatedBrokerProtocol.Redemption.Invalid(FederatedBrokerProtocol.UNSUPPORTED_GRANT_TYPE));
    }

    @Test
    void shouldRefuseRedemptionWithoutVerifier() {

        final Map<String, String> values = redemptionParameters();
        values.remove(FederatedBrokerProtocol.CODE_VERIFIER);

        assertThat(FederatedBrokerProtocol.redemption(FederatedBrokerFixtures.parameters(values)))
            .isEqualTo(new FederatedBrokerProtocol.Redemption.Invalid(FederatedBrokerProtocol.INVALID_REQUEST));
    }

    @Test
    void shouldAnswerRedemptionProvingVerifier() {

        final FederatedBrokerProtocol.Redemption.Valid redemption
            = FederatedBrokerFixtures.redemption(CODE, FederatedBrokerFixtures.VERIFIER);

        assertThat(FederatedBrokerProtocol.answers(handoff(), redemption, FederatedIntent.SIGN_IN,
            FederatedBrokerFixtures.NOW)).isTrue();
    }

    @Test
    void shouldRefuseRedemptionWithWrongVerifier() {

        final FederatedBrokerProtocol.Redemption.Valid redemption
            = FederatedBrokerFixtures.redemption(CODE, ProofKey.newCode());

        assertThat(FederatedBrokerProtocol.answers(handoff(), redemption, FederatedIntent.SIGN_IN,
            FederatedBrokerFixtures.NOW)).isFalse();
    }

    @Test
    void shouldRefuseSignInCodeRedeemedForConnect() {

        final FederatedBrokerProtocol.Redemption.Valid redemption
            = FederatedBrokerFixtures.redemption(CODE, FederatedBrokerFixtures.VERIFIER);

        assertThat(FederatedBrokerProtocol.answers(handoff(), redemption, FederatedIntent.CONNECT,
            FederatedBrokerFixtures.NOW)).isFalse();
    }

    @Test
    void shouldRefuseRedemptionAfterExpiry() {

        final FederatedBrokerProtocol.Redemption.Valid redemption
            = FederatedBrokerFixtures.redemption(CODE, FederatedBrokerFixtures.VERIFIER);

        assertThat(FederatedBrokerProtocol.answers(handoff(), redemption, FederatedIntent.SIGN_IN,
            FederatedBrokerFixtures.NOW.plus(FederatedBrokerFixtures.CODE_LIFETIME))).isFalse();
    }

    @Test
    void shouldNameRedirectMismatchWhenRedeemedOnAnotherLoopbackPort() {

        final FederatedBrokerProtocol.Redemption.Valid redemption = new FederatedBrokerProtocol.Redemption.Valid(CODE,
            FederatedBrokerFixtures.DESKTOP, "http://127.0.0.1:1/callback", FederatedBrokerFixtures.VERIFIER);

        assertThat(FederatedBrokerProtocol.refusalOf(handoff(), redemption, FederatedIntent.SIGN_IN,
            FederatedBrokerFixtures.NOW)).isEqualTo("the code was sent to another redirect URI");
    }

    /**
     * Decides a start request, where only the {@code google} registration
     * exists and connecting is not offered.
     *
     * @param  provider The registration the request names.
     * @param  values   The request's parameters.
     * @return          The decision.
     */
    private FederatedBrokerProtocol.Start start(final String provider, final Map<String, String> values) {

        return FederatedBrokerProtocol.start(provider, FederatedBrokerFixtures.parameters(values), policy,
            FederatedLoginFixtures.GOOGLE.equals(provider), false);
    }

    /**
     * The parameters of a well-formed redemption.
     *
     * @return The parameters, in a mutable map.
     */
    private static Map<String, String> redemptionParameters() {

        final Map<String, String> values = new LinkedHashMap<>();
        values.put(FederatedBrokerProtocol.GRANT_TYPE, FederatedBrokerProtocol.AUTHORIZATION_CODE);
        values.put(FederatedBrokerProtocol.CODE, ProofKey.newCode());
        values.put(FederatedBrokerProtocol.CLIENT_ID, FederatedBrokerFixtures.DESKTOP);
        values.put(FederatedBrokerProtocol.REDIRECT_URI, FederatedBrokerFixtures.LOOPBACK_REDIRECT);
        values.put(FederatedBrokerProtocol.CODE_VERIFIER, FederatedBrokerFixtures.VERIFIER);

        return values;
    }

    /**
     * The hand-off a desktop sign-in keeps, expiring a code lifetime from now.
     *
     * @return The hand-off.
     */
    private static FederatedHandoff handoff() {

        return FederatedBrokerFixtures.desktopRequest()
            .handoffFor(FederatedBrokerFixtures.IDENTITY,
                FederatedBrokerFixtures.NOW.plus(FederatedBrokerFixtures.CODE_LIFETIME));
    }
}
