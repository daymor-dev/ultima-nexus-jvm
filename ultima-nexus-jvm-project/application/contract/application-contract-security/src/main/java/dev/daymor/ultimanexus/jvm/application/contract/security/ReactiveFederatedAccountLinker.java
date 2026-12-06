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
 * Resolves an identity asserted by an external provider to an account of the
 * application's own, without blocking — the reactive peer of
 * {@link FederatedAccountLinker}.
 *
 * <p>
 * The link runs inside the provider callback. On a reactive stack that
 * callback is served on an event-loop thread, so a linker that reads or writes
 * accounts through a non-blocking store (R2DBC, a reactive HTTP client) must
 * return a publisher rather than an answer: a blocking lookup there stalls
 * every request sharing the thread.
 * </p>
 *
 * <p>
 * The contract is the same as the blocking one, expressed as a publisher.
 * <strong>Completing empty refuses the sign-in</strong>, exactly as returning
 * {@code null} does from {@link FederatedAccountLinker}; emitting one
 * {@link LinkedAccount} admits the person as that account. Only the first element
 * is read. An error fails the sign-in.
 * </p>
 *
 * <p>
 * The emitted account's {@link Principal#id() principal id} becomes the
 * authentication's name, exactly as with the blocking linker, and the
 * application's own account object attached to it reaches a broker hook
 * unchanged. A reactive
 * application that supplies only a blocking {@link FederatedAccountLinker}
 * still signs people in: that linker is run on a scheduler meant for blocking
 * work, never on the event loop.
 * </p>
 *
 * <p>
 * The type is {@link Flow.Publisher} so the contract stays free of any reactive
 * library. A publisher built from Reactor should be converted with the
 * framework's context-preserving adapter, so a value the chain placed in the
 * subscriber context still reaches the store below.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * ReactiveFederatedAccountLinker accountLinker(AccountRepository accounts) {
 *
 *     return identity -> ReactorFlow.toFlow(accounts.findByFederatedKey(identity.key())
 *         .map(account -> LinkedAccount
 *             .of(new Principal(account.id().toString(), account.name(), account.roles(), Map.of()), account)));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedAccountLinker
 * @see    FederatedIdentity
 * @see    LinkedAccount
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveFederatedAccountLinker {

    /**
     * Resolves the asserted identity to an account, or refuses it.
     *
     * @param  identity The identity the provider asserted.
     * @return          A publisher emitting the account the application
     *                  recognises, or completing empty to refuse the sign-in.
     */
    Flow.Publisher<LinkedAccount> link(FederatedIdentity identity);
}
