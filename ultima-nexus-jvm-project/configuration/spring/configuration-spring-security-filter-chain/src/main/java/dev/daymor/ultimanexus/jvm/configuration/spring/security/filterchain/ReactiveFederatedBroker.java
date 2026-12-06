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

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedCredential;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIntent;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Issues and redeems brokered sign-ins on the reactive stack — the peer of
 * {@link FederatedBroker}, making the same decisions without blocking.
 *
 * <p>
 * Each collaborator is non-blocking. A blocking one the application supplied
 * is adapted by {@link ReactiveFederatedOffloading}, which runs it on
 * Reactor's bounded-elastic scheduler and never on the event loop.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FederatedBroker
 * @see    ReactiveFederatedOffloading
 * @since  0.9.0
 */
final class ReactiveFederatedBroker {

    /** Keeps hand-offs until they are redeemed. */
    private final ReactiveFederatedHandoffStore store;

    /** Resolves a redeemed identity to an account. */
    private final ReactiveFederatedAccountLinker linker;

    /** Issues the credential for a linked account. */
    private final ReactiveFederatedBrokerHook hook;

    /** Attaches an identity to a signed-in account, when connecting is offered. */
    private final @Nullable ReactiveFederatedConnector connector;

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
    ReactiveFederatedBroker(
        final ReactiveFederatedHandoffStore store, final ReactiveFederatedAccountLinker linker,
        final ReactiveFederatedBrokerHook hook, final @Nullable ReactiveFederatedConnector connector,
        final Duration codeLifetime, final Clock clock) {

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
     * @return          The code to send to the client's redirect URI, once
     *                  kept.
     */
    Mono<String> issue(final FederatedBrokerRequest request, final FederatedIdentity identity) {

        final String code = ProofKey.newCode();
        final FederatedHandoff handoff = request.handoffFor(identity, clock.instant().plus(codeLifetime));

        return ReactorFlow.toMono(store.save(ProofKey.hashOf(code), handoff)).thenReturn(code);
    }

    /**
     * Redeems a sign-in code for the application's credential.
     *
     * @param  redemption The redemption request.
     * @return            The credential, or empty when the code, the account
     *                    link or the hook refused.
     */
    Mono<FederatedCredential> signIn(final FederatedBrokerProtocol.Redemption.Valid redemption) {

        return redeemed(redemption, FederatedIntent.SIGN_IN)
            .flatMap(handoff -> ReactorFlow.toMono(linker.link(handoff.identity()))
                .switchIfEmpty(Mono.fromRunnable(() -> FederatedBrokerRefusals.unlinked(handoff.identity().provider())))
                .flatMap(account -> ReactorFlow.toMono(hook.complete(account, handoff))
                    .switchIfEmpty(Mono.fromRunnable(() -> FederatedBrokerRefusals.hookRefused(handoff.clientId())))));
    }

    /**
     * Redeems a connect code for the signed-in account.
     *
     * @param  accountId  The signed-in account.
     * @param  redemption The redemption request.
     * @return            What the attempt came to.
     */
    Mono<FederatedConnectOutcome>
        connect(final String accountId, final FederatedBrokerProtocol.Redemption.Valid redemption) {

        final ReactiveFederatedConnector installed = connector;

        if (installed == null) {

            return Mono.just(FederatedConnectOutcome.REFUSED);
        }

        return redeemed(redemption, FederatedIntent.CONNECT)
            .flatMap(handoff -> ReactorFlow.toMono(installed.connect(accountId, handoff.identity())))
            .defaultIfEmpty(FederatedConnectOutcome.REFUSED);
    }

    /**
     * The identities attached to the signed-in account.
     *
     * @param  accountId The signed-in account.
     * @return           Its identities; empty when connecting is not offered.
     */
    Flux<ConnectedIdentity> connected(final String accountId) {

        final ReactiveFederatedConnector installed = connector;

        if (installed == null) {

            return Flux.empty();
        }

        return ReactorFlow.toFlux(installed.connected(accountId));
    }

    /**
     * Removes the signed-in account's identity at a provider.
     *
     * @param  accountId The signed-in account.
     * @param  provider  The provider's registration id.
     * @return           What the attempt came to: not connected when the
     *                   connector completes empty, refused when connecting is
     *                   not offered.
     */
    Mono<FederatedDisconnectOutcome> disconnect(final String accountId, final String provider) {

        final ReactiveFederatedConnector installed = connector;

        if (installed == null) {

            return Mono.just(FederatedDisconnectOutcome.REFUSED);
        }

        return ReactorFlow.toMono(installed.disconnect(accountId, provider))
            .defaultIfEmpty(FederatedDisconnectOutcome.NOT_CONNECTED);
    }

    /**
     * Spends the presented code and emits its hand-off when the redemption
     * matches it.
     *
     * @param  redemption The redemption request.
     * @param  intent     What the endpoint redeems for.
     * @return            The hand-off, or empty when refused.
     */
    private Mono<FederatedHandoff> redeemed(
        final FederatedBrokerProtocol.Redemption.Valid redemption, final FederatedIntent intent) {

        return ReactorFlow.toMono(store.take(ProofKey.hashOf(redemption.code())))
            .switchIfEmpty(Mono.fromRunnable(() -> FederatedBrokerRefusals.unknownCode(redemption.clientId())))
            .filter(kept -> answers(kept, redemption, intent));
    }

    /**
     * Whether a kept hand-off answers the redemption, recording why not.
     *
     * @param  kept       The hand-off the code was kept under.
     * @param  redemption The redemption presenting the code.
     * @param  intent     What the endpoint redeems for.
     * @return            {@code true} when the redemption may proceed.
     */
    private boolean answers(
        final FederatedHandoff kept, final FederatedBrokerProtocol.Redemption.Valid redemption,
        final FederatedIntent intent) {

        final String refusal = FederatedBrokerProtocol.refusalOf(kept, redemption, intent, clock.instant());

        if (refusal != null) {

            FederatedBrokerRefusals.mismatch(redemption.clientId(), refusal);
        }

        return refusal == null;
    }
}
