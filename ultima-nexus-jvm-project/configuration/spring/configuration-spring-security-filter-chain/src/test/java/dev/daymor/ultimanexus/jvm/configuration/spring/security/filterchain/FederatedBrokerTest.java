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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedBroker}: a code is spent by its first
 * redemption, and the account is decided only after the verifier is proved.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerTest {

    /** The credential the probe hook issues. */
    private static final FederatedCredential CREDENTIAL
        = FederatedCredential.bearer("issued", FederatedBrokerFixtures.CODE_LIFETIME);

    /** Every identity the probe linker was asked about. */
    private final List<FederatedIdentity> linked = new ArrayList<>();

    /** Links every identity to the fixture account, recording each. */
    private final FederatedAccountLinker linker = identity -> {

        linked.add(identity);

        return FederatedLoginFixtures.LINKED_ACCOUNT;
    };

    /** Every account and client the probe hook completed a sign-in for. */
    private final List<String> completed = new ArrayList<>();

    /** Issues the fixture credential, recording whom for. */
    private final FederatedBrokerHook hook = (account, handoff) -> {

        completed.add(account.principal().id() + "@" + handoff.clientId());

        return CREDENTIAL;
    };

    @Test
    void shouldIssueCredentialWhenVerifierProvesChallenge() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        assertThat(broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)))
            .isEqualTo(CREDENTIAL);
    }

    @Test
    void shouldHandHookLinkedAccountAndRedeemingClient() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER));

        assertThat(completed)
            .containsExactly(FederatedLoginFixtures.ACCOUNT_ID + "@" + FederatedBrokerFixtures.DESKTOP);
    }

    @Test
    void shouldHandHookAccountObjectLinkerAttached() {

        final Object row = new Object();
        final List<Object> received = new ArrayList<>();
        final FederatedBroker broker
            = broker(identity -> LinkedAccount.of(FederatedLoginFixtures.ACCOUNT, row), (account, handoff) -> {

                account.account(Object.class).ifPresent(received::add);

                return CREDENTIAL;
            });
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER));

        assertThat(received).containsExactly(row);
    }

    @Test
    void shouldRefuseSecondRedemptionOfSameCode() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);
        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER));

        assertThat(broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER))).isNull();
    }

    @Test
    void shouldSpendCodeWhenVerifierIsWrong() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);
        broker.signIn(FederatedBrokerFixtures.redemption(code, ProofKey.newCode()));

        assertThat(broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER))).isNull();
    }

    @Test
    void shouldNotAskLinkerWhenVerifierIsWrong() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        broker.signIn(FederatedBrokerFixtures.redemption(code, ProofKey.newCode()));

        assertThat(linked).isEmpty();
    }

    @Test
    void shouldRefuseRedemptionWhenLinkerRefuses() {

        final FederatedBroker broker = brokerLinkingWith(identity -> null);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        assertThat(broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER))).isNull();
    }

    @Test
    void shouldRefuseConnectWhenNoConnectorIsInstalled() {

        final FederatedBroker broker = brokerLinkingWith(linker);
        final String code = broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY);

        assertThat(broker.connect(FederatedLoginFixtures.ACCOUNT_ID,
            FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)))
            .isEqualTo(FederatedConnectOutcome.REFUSED);
    }

    @Test
    void shouldListNothingAndRefuseRemovalWhenNoConnectorIsInstalled() {

        final FederatedBroker broker = brokerLinkingWith(linker);

        assertThat(broker.connected(FederatedLoginFixtures.ACCOUNT_ID)).isEmpty();
        assertThat(broker.disconnect(FederatedLoginFixtures.ACCOUNT_ID, FederatedLoginFixtures.GITHUB))
            .isEqualTo(FederatedDisconnectOutcome.REFUSED);
    }

    /**
     * A broker over an in-memory store with the given account link.
     *
     * @param  accountLinker The account link.
     * @return               The broker.
     */
    private FederatedBroker brokerLinkingWith(final FederatedAccountLinker accountLinker) {

        return broker(accountLinker, hook);
    }

    /**
     * A broker over an in-memory store with the given account link and hook.
     *
     * @param  accountLinker The account link.
     * @param  brokerHook    The hook issuing the credential.
     * @return               The broker.
     */
    private static
        FederatedBroker broker(final FederatedAccountLinker accountLinker, final FederatedBrokerHook brokerHook) {

        return new FederatedBroker(
            new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(),
                InMemoryFederatedHandoffStore.DEFAULT_CAPACITY),
            accountLinker, brokerHook, null, FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.fixedClock());
    }
}
