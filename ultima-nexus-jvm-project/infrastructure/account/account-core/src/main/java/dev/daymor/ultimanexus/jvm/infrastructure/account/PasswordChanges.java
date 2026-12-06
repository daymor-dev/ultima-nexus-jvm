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
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.EmailRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Changes the password of a signed-in account.
 *
 * <p>
 * A change needs the current password (which counts towards the sign-in backoff) <em>and</em> the code mailed to
 * the account's confirmed address, so a stolen access token alone cannot change it. It ends every other session and
 * hands the requesting device a fresh pair, so the person who changed the password stays signed in and nobody else
 * does. The owner is told by mail. An emailless account (see {@link EmailRequiredException}) is refused. A code that
 * fails the password policy is not used up.
 * </p>
 *
 * {@snippet :
 *
 * TokenResponse pair = Publishers.await(changes.changePassword(accountId, current, code, replacement, Locale.ENGLISH));
 * }
 *
 * @author Malcolm Rozé
 * @see    FirstPassword
 * @since  0.9.0
 */
public final class PasswordChanges {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The password policy and hashing. */
    private final NewPasswords passwords;

    /** The one-time codes. */
    private final OneTimeTokenService codes;

    /** Sends the mails. */
    private final AccountMailer mailer;

    /** Checks the current password. */
    private final SignInService signIn;

    /** The shared steps of a change of password. */
    private final PasswordSwap swap;

    /**
     * Creates the changes.
     *
     * @param directory the directory of accounts.
     * @param proof     the services that prove the owner's presence and end the sessions.
     * @param security  the password policy and hashing.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public PasswordChanges(
        final AccountDirectory directory, final Proof proof, final PasswordSecurity security,
        final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.passwords = new NewPasswords(security.policy(), security.hashing());
        this.codes = support.getCodes();
        this.mailer = support.getMailer();
        this.signIn = proof.getSignIn();
        this.swap = new PasswordSwap(directory, proof.getFamilies(), support);
    }

    /**
     * Mails the code that confirms a password change to the address of the account.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> sent = changes.requestCode(accountId, Locale.ENGLISH);
     * }
     *
     * @param  accountId the signed-in account.
     * @param  locale    the language of the mail.
     * @return           a publisher completing once the code was sent, or at once when one was sent inside the
     *                   resend interval.
     */
    public Flow.Publisher<Void> requestCode(final UUID accountId, final Locale locale) {

        return ReactorFlow
            .toFlow(
                ReactorFlow.toMono(directory.findById(accountId))
                    .filter(account -> !account.emailless())
                    .switchIfEmpty(Mono.error(EmailRequiredException::new))
                    .filter(account -> account.email() != null && account.emailVerifiedAt() != null)
                    .switchIfEmpty(Mono.error(() -> new InvalidAccountRequestException(
                        List.of("A confirmed email address is needed to change the password."))))
                    .flatMap(
                        account -> codes.issueUnlessRecent(accountId, OneTimePurpose.PASSWORD_CHANGE, account.email())
                            .flatMap(code -> mailer.send(new AccountMail(AccountMailType.CHANGE_PASSWORD,
                                Objects.requireNonNull(account.email()), account.username(), code.secret(),
                                code.validFor(), locale))))
                    .then());
    }

    /**
     * Changes the password, given the current one and the mailed code.
     *
     * {@snippet :
     *
     * Flow.Publisher<TokenResponse> pair = changes.changePassword(accountId, current, code, replacement, locale);
     * }
     *
     * @param  accountId       the signed-in account.
     * @param  currentPassword the password in force.
     * @param  code            the code mailed to the account's address.
     * @param  newPassword     the new password, exactly as typed.
     * @param  locale          the language of the notice.
     * @return                 a publisher emitting the fresh pair of the requesting device; every other session
     *                         has ended.
     */
    public Flow.Publisher<TokenResponse> changePassword(
        final UUID accountId, final String currentPassword, final String code, final String newPassword,
        final Locale locale) {

        return ReactorFlow.toFlow(ReactorFlow.toMono(signIn.verifyPassword(accountId, currentPassword))
            .flatMap(account -> codes.peek(code, OneTimePurpose.PASSWORD_CHANGE.name(), accountId)
                .flatMap(stored -> passwords.accept(newPassword, PasswordSwap.context(account))
                    .flatMap(hash -> codes.claim(stored)
                        .then(swap.replace(account, account.passwordHash(), hash, AccountEventType.PASSWORD_CHANGED))))
                .then(swap.notice(account, locale))
                .thenReturn(account))
            .flatMap(swap::freshPair));
    }
}
