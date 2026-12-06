/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Gives an account made by a federated sign-in its first password, so it can also sign in with a username.
 *
 * <p>
 * The access token must show a recent sign-in (step-up), since the account has no password to ask for. The hash is
 * written only while the account still has none, so two requests cannot both win. Like any change of password it
 * ends every other session and hands the requesting device a fresh pair.
 * </p>
 *
 * {@snippet :
 *
 * TokenResponse pair = Publishers.await(first.add(accountId, claims, password, Locale.ENGLISH));
 * }
 *
 * @author Malcolm Rozé
 * @see    PasswordChanges
 * @since  0.9.0
 */
public final class FirstPassword {

    /** The password policy and hashing. */
    private final NewPasswords passwords;

    /** The proof a sensitive action asks for. */
    private final SensitiveAction sensitive;

    /** The shared steps of a change of password. */
    private final PasswordSwap swap;

    /**
     * Creates the flow.
     *
     * @param directory the directory of accounts.
     * @param proof     the services that prove the owner's presence and end the sessions.
     * @param security  the password policy and hashing.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public FirstPassword(
        final AccountDirectory directory, final Proof proof, final PasswordSecurity security,
        final FlowSupport support) {

        this.passwords = new NewPasswords(security.policy(), security.hashing());
        this.sensitive = new SensitiveAction(directory, proof.getSignIn(), proof.getStepUp());
        this.swap = new PasswordSwap(directory, proof.getFamilies(), support);
    }

    /**
     * Sets the first password.
     *
     * {@snippet :
     *
     * Flow.Publisher<TokenResponse> pair = first.add(accountId, claims, newPassword, locale);
     * }
     *
     * @param  accountId   the signed-in account.
     * @param  claims      the claims of its access token, which must show a recent sign-in.
     * @param  newPassword the password, exactly as typed.
     * @param  locale      the language of the notice.
     * @return             a publisher emitting the fresh pair of the requesting device; every other session has
     *                     ended.
     */
    public Flow.Publisher<TokenResponse> add(
        final UUID accountId, final Map<String, Object> claims, final String newPassword, final Locale locale) {

        Objects.requireNonNull(newPassword, "newPassword");

        return ReactorFlow.toFlow(sensitive.prove(accountId, claims, null).flatMap(account -> {

            if (account.hasPassword()) {

                return Mono.<Account>error(new InvalidAccountRequestException(
                    List.of("This account already has a password: change it instead.")));
            }
            return passwords.accept(newPassword, PasswordSwap.context(account))
                .flatMap(hash -> swap.replace(account, null, hash, AccountEventType.PASSWORD_SET))
                .then(swap.notice(account, locale))
                .thenReturn(account);
        }).flatMap(swap::freshPair));
    }
}
