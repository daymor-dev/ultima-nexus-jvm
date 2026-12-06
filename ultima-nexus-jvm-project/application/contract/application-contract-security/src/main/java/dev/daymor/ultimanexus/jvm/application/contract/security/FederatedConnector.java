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

import java.util.List;

/**
 * Manages the provider identities attached to the account that is already
 * signed in, in broker mode: attaching one, listing them, removing one.
 *
 * <p>
 * Attaching is the safe way to let a person sign in with a provider next
 * time: they prove they own the account by being signed in to it when they
 * redeem the code, so nothing has to be matched on an email address. Listing
 * and removing are what an account screen needs beside it. Optional — without
 * a connector bean the signed-in routes are not installed, and a client
 * asking to connect is refused when it starts the round trip.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * FederatedConnector connector(FederatedLinks links) {
 *
 *     return new FederatedConnector() {
 *
 *         @Override
 *         public FederatedConnectOutcome connect(String accountId, FederatedIdentity identity) {
 *
 *             return links.attach(accountId, identity)
 *                 ? FederatedConnectOutcome.CONNECTED : FederatedConnectOutcome.TAKEN;
 *         }
 *
 *         @Override
 *         public List<ConnectedIdentity> connected(String accountId) {
 *
 *             return links.of(accountId).stream().map(FederatedLink::toConnectedIdentity).toList();
 *         }
 *
 *         @Override
 *         public FederatedDisconnectOutcome disconnect(String accountId, String provider) {
 *
 *             return links.detach(accountId, provider);
 *         }
 *     };
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedConnector
 * @since  0.9.0
 */
public interface FederatedConnector {

    /**
     * Attaches the identity to the account, or says why not.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @param  identity  Who the provider vouched for.
     * @return           What the attempt came to.
     */
    FederatedConnectOutcome connect(String accountId, FederatedIdentity identity);

    /**
     * The identities attached to the account, in the order they are shown.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @return           Its identities; empty when none is attached.
     */
    List<ConnectedIdentity> connected(String accountId);

    /**
     * Removes the account's identity at a provider, or says why not.
     *
     * @param  accountId The signed-in account — the authentication's name.
     * @param  provider  The provider's registration id, as the client named
     *                   it.
     * @return           What the attempt came to.
     */
    FederatedDisconnectOutcome disconnect(String accountId, String provider);
}
