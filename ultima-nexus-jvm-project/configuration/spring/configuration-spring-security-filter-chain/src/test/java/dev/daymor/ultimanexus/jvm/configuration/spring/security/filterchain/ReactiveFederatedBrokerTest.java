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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveFederatedBroker}: the same decisions as the
 * servlet broker, and blocking collaborators kept off the calling thread.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFederatedBrokerTest {

    /** The credential the probe hook issues. */
    private static final FederatedCredential CREDENTIAL
        = FederatedCredential.bearer("issued", FederatedBrokerFixtures.CODE_LIFETIME);

    /** The threads the blocking hook ran on. */
    private final List<Thread> hookThreads = new ArrayList<>();

    /** Links every identity to the fixture account. */
    private final ReactiveFederatedAccountLinker linker
        = identity -> ReactorFlow.toFlow(Mono.just(FederatedLoginFixtures.LINKED_ACCOUNT));

    /** A blocking hook, offloaded, recording where it ran. */
    private final ReactiveFederatedBrokerHook hook = ReactiveFederatedOffloading.hook((account, handoff) -> {

        hookThreads.add(Thread.currentThread());

        return CREDENTIAL;
    });

    @Test
    void shouldIssueCredentialWhenVerifierProvesChallenge() {

        final ReactiveFederatedBroker broker = broker(null);
        final String code = issued(broker);

        assertThat(broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)).block())
            .isEqualTo(CREDENTIAL);
    }

    @Test
    void shouldCompleteEmptyWhenCodeIsRedeemedTwice() {

        final ReactiveFederatedBroker broker = broker(null);
        final String code = issued(broker);
        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)).block();

        assertThat(
            broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)).blockOptional())
            .isEmpty();
    }

    @Test
    void shouldHandHookAccountObjectLinkerAttached() {

        final Object row = new Object();
        final List<Object> received = new ArrayList<>();
        final ReactiveFederatedBroker broker
            = broker(identity -> ReactorFlow.toFlow(Mono.just(LinkedAccount.of(FederatedLoginFixtures.ACCOUNT, row))),
                (account, handoff) -> {

                    account.account(Object.class).ifPresent(received::add);

                    return ReactorFlow.toFlow(Mono.just(CREDENTIAL));
                }, null);
        final String code = issued(broker);

        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)).block();

        assertThat(received).containsExactly(row);
    }

    @Test
    void shouldRunBlockingHookOffCallingThread() {

        final ReactiveFederatedBroker broker = broker(null);
        final String code = issued(broker);

        broker.signIn(FederatedBrokerFixtures.redemption(code, FederatedBrokerFixtures.VERIFIER)).block();

        assertThat(hookThreads).doesNotContain(Thread.currentThread()).hasSize(1);
    }

    @Test
    void shouldConnectThroughInstalledConnector() {

        final ReactiveFederatedBroker broker = broker(
            ReactiveFederatedOffloading.connector(new FederatedConnectorProbe(FederatedDisconnectOutcome.REFUSED)));
        final FederatedBrokerRequest connecting = new FederatedBrokerRequest(FederatedLoginFixtures.GOOGLE,
            FederatedIntent.CONNECT, FederatedBrokerFixtures.DESKTOP, FederatedBrokerFixtures.LOOPBACK_REDIRECT,
            FederatedBrokerFixtures.STATE, FederatedBrokerFixtures.CHALLENGE);
        final String code = broker.issue(connecting, FederatedBrokerFixtures.IDENTITY).block();

        assertThat(
            broker
                .connect(FederatedLoginFixtures.ACCOUNT_ID,
                    FederatedBrokerFixtures.redemption(String.valueOf(code), FederatedBrokerFixtures.VERIFIER))
                .block())
            .isEqualTo(FederatedConnectOutcome.CONNECTED);
    }

    @Test
    void shouldAnswerNotConnectedWhenConnectorCompletesEmpty() {

        final ReactiveFederatedBroker broker = broker(new ReactiveFederatedConnector() {

            @Override
            public Flow.Publisher<FederatedConnectOutcome> connect(
                final String accountId, final FederatedIdentity identity) {

                return ReactorFlow.toFlow(Mono.empty());
            }

            @Override
            public Flow.Publisher<ConnectedIdentity> connected(final String accountId) {

                return ReactorFlow.toFlow(Flux.empty());
            }

            @Override
            public
                Flow.Publisher<FederatedDisconnectOutcome> disconnect(final String accountId, final String provider) {

                return ReactorFlow.toFlow(Mono.empty());
            }
        });

        assertThat(broker.disconnect(FederatedLoginFixtures.ACCOUNT_ID, FederatedLoginFixtures.GITHUB).block())
            .isEqualTo(FederatedDisconnectOutcome.NOT_CONNECTED);
    }

    @Test
    void shouldRefuseDisconnectWhenNoConnectorIsInstalled() {

        assertThat(broker(null).disconnect(FederatedLoginFixtures.ACCOUNT_ID, FederatedLoginFixtures.GITHUB).block())
            .isEqualTo(FederatedDisconnectOutcome.REFUSED);
    }

    @Test
    void shouldListBlockingConnectorsIdentitiesOffCallingThread() {

        final ReactiveFederatedBroker broker = broker(ReactiveFederatedOffloading
            .connector(new FederatedConnectorProbe(FederatedDisconnectOutcome.DISCONNECTED)));

        assertThat(broker.connected(FederatedLoginFixtures.ACCOUNT_ID).collectList().block())
            .containsExactly(FederatedConnectorProbe.GITHUB_IDENTITY, FederatedConnectorProbe.GOOGLE_IDENTITY);
    }

    /**
     * A broker over an offloaded in-memory store.
     *
     * @param  connector The connector, or {@code null} for none.
     * @return           The broker.
     */
    private ReactiveFederatedBroker broker(final @Nullable ReactiveFederatedConnector connector) {

        return broker(linker, hook, connector);
    }

    /**
     * A broker over an offloaded in-memory store with the given collaborators.
     *
     * @param  accountLinker The account link.
     * @param  brokerHook    The hook issuing the credential.
     * @param  connector     The connector, or {@code null} for none.
     * @return               The broker.
     */
    private static ReactiveFederatedBroker broker(
        final ReactiveFederatedAccountLinker accountLinker, final ReactiveFederatedBrokerHook brokerHook,
        final @Nullable ReactiveFederatedConnector connector) {

        return new ReactiveFederatedBroker(
            ReactiveFederatedOffloading.store(new InMemoryFederatedHandoffStore(FederatedBrokerFixtures.fixedClock(),
                InMemoryFederatedHandoffStore.DEFAULT_CAPACITY)),
            accountLinker, brokerHook, connector, FederatedBrokerFixtures.CODE_LIFETIME,
            FederatedBrokerFixtures.fixedClock());
    }

    /**
     * Issues a code for the desktop sign-in.
     *
     * @param  broker The broker.
     * @return        The code.
     */
    private static String issued(final ReactiveFederatedBroker broker) {

        return String
            .valueOf(broker.issue(FederatedBrokerFixtures.desktopRequest(), FederatedBrokerFixtures.IDENTITY).block());
    }
}
