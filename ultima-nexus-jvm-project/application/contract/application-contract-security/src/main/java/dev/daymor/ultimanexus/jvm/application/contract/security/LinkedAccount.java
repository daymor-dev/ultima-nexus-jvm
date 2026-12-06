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

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The account a {@link FederatedAccountLinker} resolved a provider identity to.
 *
 * <p>
 * The {@link #principal() principal} is what the framework authenticates: its id becomes the authentication's
 * name and its roles are what {@code @Secured} matches on. The optional {@link #account() account} is the
 * application's own account object — the entity or record the linker already read to build that principal.
 * It travels from the linker to the {@link FederatedBrokerHook} unchanged, so a hook that issues a session
 * for the account does not read it a second time.
 * </p>
 *
 * <p>
 * The framework never inspects the attached object; only the application's own linker and hook agree on
 * its type, and the hook reads it back with {@link #account(Class)}.
 * </p>
 *
 * {@snippet :
 *
 * FederatedAccountLinker linker = identity -> accounts.findByFederatedKey(identity.key())
 *     .map(account -> LinkedAccount.of(account.toPrincipal(), account))
 *     .orElse(null);
 *
 * FederatedBrokerHook hook = (linked, handoff) -> linked.account(Account.class)
 *     .map(account -> sessions.open(account, handoff.clientId()))
 *     .orElse(null);
 * }
 *
 * @param  principal The authenticated identity of the account.
 * @param  account   The application's own account object, or {@code null} when the linker attached none.
 * @author           Malcolm Rozé
 * @see              FederatedAccountLinker
 * @see              FederatedBrokerHook
 * @since            0.9.0
 */
public record LinkedAccount(Principal principal, @Nullable Object account) {

    /**
     * Validates the principal.
     *
     * @param principal The authenticated identity of the account.
     * @param account   The application's own account object, or {@code null}.
     */
    public LinkedAccount {

        Objects.requireNonNull(principal, "principal");
    }

    /**
     * A linked account that carries only its principal.
     *
     * @param  principal The authenticated identity of the account.
     * @return           The linked account, with no account object attached.
     */
    public static LinkedAccount of(final Principal principal) {

        return new LinkedAccount(principal, null);
    }

    /**
     * A linked account that carries the application's own account object beside its principal.
     *
     * @param  principal The authenticated identity of the account.
     * @param  account   The application's own account object.
     * @return           The linked account.
     */
    public static LinkedAccount of(final Principal principal, final Object account) {

        return new LinkedAccount(principal, Objects.requireNonNull(account, "account"));
    }

    /**
     * Reads the attached account object as the given type.
     *
     * @param  <A>  The application's account type.
     * @param  type The type the linker attached.
     * @return      The attached object, or empty when none is attached or it is not an instance of the type.
     */
    public <A> Optional<A> account(final Class<A> type) {

        return Optional.ofNullable(account).filter(type::isInstance).map(type::cast);
    }
}
