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

import java.time.Clock;
import java.time.Duration;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;
import dev.daymor.ultimanexus.jvm.application.contract.security.LinkedAccount;

/**
 * Issues and redeems brokered sign-ins on the servlet stack.
 *
 * <p>
 * The provider callback only issues a code; every decision about the account
 * waits for the redemption, after the verifier has been proved. A code is
 * spent by the first redemption that presents it, whatever that redemption
 * then decides.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBroker
 * @since  0.9.0
 */
final class FederatedBroker {

    /** Keeps hand-offs until they are redeemed. */
    private final FederatedHandoffStore store;

    /** Resolves a redeemed identity to an account. */
    private final FederatedAccountLinker linker;

    /** Issues the credential for a linked account. */
    private final FederatedBrokerHook hook;

    /** Attaches an identity to a signed-in account, when connecting is offered. */
    private final @Nullable FederatedConnector connector;

    /** How long a code may be redeemed. */
    private final Duration codeLifetime;

    /** The clock expiry is measured against. */
    private final Clock clock;

    /**
     * Creates the broker.
     *
     * @param store        Keeps hand-offs until they are redeemed.
     * @param linker       Resolves a redeemed identity to an account.
     * @param hook         Issues the credential.
     * @param connector    Attaches an identity to a signed-in account, or
     *                     {@code null} when connecting is not offered.
     * @param codeLifetime How long a code may be redeemed.
     * @param clock        The clock expiry is measured against.
     */
    FederatedBroker(
        final FederatedHandoffStore store, final FederatedAccountLinker linker, final FederatedBrokerHook hook,
        final @Nullable FederatedConnector connector, final Duration codeLifetime, final Clock clock) {

        this.store = store;
        this.linker = linker;
        this.hook = hook;
        this.connector = connector;
        this.codeLifetime = codeLifetime;
        this.clock = clock;
    }

    /**
     * Whether a client may start a round trip to connect a provider.
     *
     * @return {@code true} when a connector is installed.
     */
    boolean offersConnect() {

        return connector != null;
    }

    /**
     * Keeps what the provider vouched for behind a new one-time code.
     *
     * @param  request  The pending client request.
     * @param  identity Who the provider vouched for.
     * @return          The code to send to the client's redirect URI.
     */
    String issue(final FederatedBrokerRequest request, final FederatedIdentity identity) {

        final String code = ProofKey.newCode();
        store.save(ProofKey.hashOf(code), request.handoffFor(identity, clock.instant().plus(codeLifetime)));

        return code;
    }

    /**
     * Redeems a sign-in code for the application's credential.
     *
     * @param  redemption The redemption request.
     * @return            The credential, or {@code null} when the code, the
     *                    account link or the hook refused.
     */
    @Nullable
    FederatedCredential signIn(final FederatedBrokerProtocol.Redemption.Valid redemption) {

        final FederatedHandoff handoff = redeemed(redemption, FederatedIntent.SIGN_IN);

        if (handoff == null) {

            return null;
        }
        final LinkedAccount account = linker.link(handoff.identity());

        if (account == null) {

            FederatedBrokerRefusals.unlinked(handoff.identity().provider());

            return null;
        }
        final FederatedCredential credential = hook.complete(account, handoff);

        if (credential == null) {

            FederatedBrokerRefusals.hookRefused(handoff.clientId());
        }

        return credential;
    }

    /**
     * Redeems a connect code for the signed-in account.
     *
     * @param  accountId  The signed-in account.
     * @param  redemption The redemption request.
     * @return            What the attempt came to.
     */
    FederatedConnectOutcome connect(final String accountId, final FederatedBrokerProtocol.Redemption.Valid redemption) {

        final FederatedHandoff handoff = redeemed(redemption, FederatedIntent.CONNECT);

        if (handoff == null || connector == null) {

            return FederatedConnectOutcome.REFUSED;
        }

        return connector.connect(accountId, handoff.identity());
    }

    /**
     * The identities attached to the signed-in account.
     *
     * @param  accountId The signed-in account.
     * @return           Its identities; empty when connecting is not offered.
     */
    List<ConnectedIdentity> connected(final String accountId) {

        if (connector == null) {

            return List.of();
        }

        return List.copyOf(connector.connected(accountId));
    }

    /**
     * Removes the signed-in account's identity at a provider.
     *
     * @param  accountId The signed-in account.
     * @param  provider  The provider's registration id.
     * @return           What the attempt came to; refused when connecting is
     *                   not offered.
     */
    FederatedDisconnectOutcome disconnect(final String accountId, final String provider) {

        if (connector == null) {

            return FederatedDisconnectOutcome.REFUSED;
        }

        return connector.disconnect(accountId, provider);
    }

    /**
     * Spends the presented code and returns its hand-off when the redemption
     * matches it.
     *
     * @param  redemption The redemption request.
     * @param  intent     What the endpoint redeems for.
     * @return            The hand-off, or {@code null} when refused.
     */
    private @Nullable FederatedHandoff redeemed(
        final FederatedBrokerProtocol.Redemption.Valid redemption, final FederatedIntent intent) {

        final FederatedHandoff kept = store.take(ProofKey.hashOf(redemption.code()));

        if (kept == null) {

            FederatedBrokerRefusals.unknownCode(redemption.clientId());

            return null;
        }
        final String refusal = FederatedBrokerProtocol.refusalOf(kept, redemption, intent, clock.instant());

        if (refusal != null) {

            FederatedBrokerRefusals.mismatch(redemption.clientId(), refusal);

            return null;
        }

        return kept;
    }
}
