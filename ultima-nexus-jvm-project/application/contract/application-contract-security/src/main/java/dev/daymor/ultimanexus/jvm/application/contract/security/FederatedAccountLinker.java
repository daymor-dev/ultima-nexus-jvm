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
 * Resolves an identity asserted by an external provider to an account of the
 * application's own.
 *
 * <p>
 * This is the one decision federated sign-in cannot make for an application,
 * and the reason it is an interface rather than a property. A provider says
 * who signed in; only the application knows whether that person has an
 * account, what it is called locally, and which roles it carries. Those are
 * the same roles {@code @Secured} matches on, so the linker is what makes a
 * federated sign-in indistinguishable downstream from any other.
 * </p>
 *
 * <p>
 * <strong>Returning {@code null} refuses the sign-in</strong>, and refusing is
 * the correct default for an unknown person: a provider authenticating someone
 * successfully says nothing about whether this application wants them. An
 * implementation that creates an account on first sign-in is choosing open
 * registration, which is a deliberate decision and not the framework's to
 * make.
 * </p>
 *
 * <p>
 * The returned {@link LinkedAccount#principal() principal}'s
 * {@link Principal#id() id} becomes the authentication's name, so row
 * ownership and auditing record the application's account rather than the
 * provider's subject. A linker that read the application's own account to
 * build that principal attaches it with
 * {@link LinkedAccount#of(Principal, Object)}; a broker hook then receives it
 * as it is and does not read it again.
 * </p>
 *
 * <p>
 * When no linker bean is present the framework registers none, and federated
 * sign-in is not installed at all rather than admitting everyone with
 * whatever roles a default guessed. On a reactive application a
 * {@link ReactiveFederatedAccountLinker} is preferred; this blocking one is
 * then run off the event loop.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * FederatedAccountLinker accountLinker(AccountRepository accounts) {
 *
 *     return identity -> {
 *
 *         // The provider's subject is the key, never the email: an address can be re-assigned.
 *         Account account = accounts.findByFederatedKey(identity.key());
 *
 *         if (account == null) {
 *
 *             return null; // Not a person this application has an account for.
 *         }
 *         Principal principal
 *             = new Principal(account.getId(), account.getDisplayName(), account.getRoles(), identity.claims());
 *
 *         return LinkedAccount.of(principal, account);
 *     };
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedIdentity
 * @see    LinkedAccount
 * @see    ReactiveFederatedAccountLinker
 * @since  0.9.0
 */
@FunctionalInterface
public interface FederatedAccountLinker {

    /**
     * Resolves the asserted identity to an account, or refuses it.
     *
     * @param  identity The identity the provider asserted.
     * @return          The account the application recognises — its principal
     *                  and, optionally, the application's own account object —
     *                  or {@code null} to refuse the sign-in.
     */
    @Nullable
    LinkedAccount link(FederatedIdentity identity);
}
