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

import org.jspecify.annotations.Nullable;

/**
 * Completes a brokered provider sign-in by issuing the application's own
 * credential to the installed client that redeemed it.
 *
 * <p>
 * Broker mode is federated sign-in for clients that cannot hold a browser
 * session: a desktop, mobile or single-page application. The provider flow
 * ends in a one-time code sent to the client's redirect URI rather than in a
 * cookie. When the client redeems that code with its PKCE verifier, the
 * framework resolves the account through the {@link FederatedAccountLinker} —
 * only then, so nothing is linked or created for a client that cannot prove
 * the verifier — and hands the linked account and the pending request to this
 * hook, which issues whatever the application's clients authenticate with.
 * </p>
 *
 * <p>
 * The {@link LinkedAccount} is exactly what the linker returned, so the
 * application's own account object the linker attached is available through
 * {@link LinkedAccount#account(Class)} without reading it a second time.
 * </p>
 *
 * <p>
 * An application that lets the framework issue its own signed tokens needs no
 * hook: with a signing secret configured, the framework supplies one that
 * issues a short-lived bearer token naming the account and carrying its roles.
 * An application with its own session service — refresh tokens, revocation,
 * device lists — supplies this hook instead.
 * </p>
 *
 * <p>
 * <strong>Returning {@code null} refuses the redemption</strong>, and the
 * client is told only that its grant was invalid, exactly as for a wrong
 * verifier: telling the two apart would reveal whether an account exists.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * FederatedBrokerHook brokerHook(SessionService sessions) {
 *
 *     return (linked, handoff) -> linked.account(Account.class)
 *         .map(account -> sessions.open(account, handoff.clientId()))
 *         .map(pair -> FederatedCredential.bearer(pair.access(), pair.lifetime()).withRefreshToken(pair.refresh()))
 *         .orElse(null);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBrokerHook
 * @see    LinkedAccount
 * @see    FederatedHandoff
 * @since  0.9.0
 */
@FunctionalInterface
public interface FederatedBrokerHook {

    /**
     * Issues the credential for a redeemed sign-in, or refuses it.
     *
     * @param  account The account the linker resolved the identity to, with
     *                 the account object it attached, if any.
     * @param  handoff The redeemed sign-in: who the provider vouched for and
     *                 which client asked.
     * @return         The credential to hand the client, or {@code null} to
     *                 refuse.
     */
    @Nullable
    FederatedCredential complete(LinkedAccount account, FederatedHandoff handoff);
}
