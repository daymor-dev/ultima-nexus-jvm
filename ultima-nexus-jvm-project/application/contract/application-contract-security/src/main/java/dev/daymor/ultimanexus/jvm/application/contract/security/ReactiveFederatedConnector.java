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

import java.util.concurrent.Flow;

/**
 * Manages the provider identities attached to the signed-in account without
 * blocking — the reactive peer of {@link FederatedConnector}.
 *
 * <p>
 * A connect that completes empty is answered as
 * {@link FederatedConnectOutcome#REFUSED}; a disconnect that completes empty
 * as {@link FederatedDisconnectOutcome#NOT_CONNECTED}. A WebFlux application
 * that supplies only a blocking {@link FederatedConnector} still works: it is
 * called on a scheduler meant for blocking work.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveFederatedConnector connector(FederatedLinks links) {
 *
 *     return new ReactiveFederatedConnector() {
 *
 *         @Override
 *         public Flow.Publisher<FederatedConnectOutcome> connect(String accountId, FederatedIdentity identity) {
 *
 *             return ReactorFlow.toFlow(links.attach(accountId, identity));
 *         }
 *
 *         @Override
 *         public Flow.Publisher<ConnectedIdentity> connected(String accountId) {
 *
 *             return ReactorFlow.toFlow(links.of(accountId).map(FederatedLink::toConnectedIdentity));
 *         }
 *
 *         @Override
 *         public Flow.Publisher<FederatedDisconnectOutcome> disconnect(String accountId, String provider) {
 *
 *             return ReactorFlow.toFlow(links.detach(accountId, provider));
 *         }
 *     };
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedConnector
 * @since  0.9.0
 */
public interface ReactiveFederatedConnector {

    /**
     * Attaches the identity to the account, or says why not.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @param  identity  Who the provider vouched for.
     * @return           A publisher emitting what the attempt came to.
     */
    Flow.Publisher<FederatedConnectOutcome> connect(String accountId, FederatedIdentity identity);

    /**
     * The identities attached to the account, in the order they are shown.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @return           A publisher emitting each identity; completing empty
     *                   when none is attached.
     */
    Flow.Publisher<ConnectedIdentity> connected(String accountId);

    /**
     * Removes the account's identity at a provider, or says why not.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @param  provider  The provider's registration id, as the client named
     *                   it.
     * @return           A publisher emitting what the attempt came to.
     */
    Flow.Publisher<FederatedDisconnectOutcome> disconnect(String accountId, String provider);
}
