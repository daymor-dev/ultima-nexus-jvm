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

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Lets a person who forgot their password choose a new one with a code mailed to their address.
 *
 * <p>
 * Asking for a reset says nothing about whether the address belongs to an account: the answer is the same for
 * every address and the lookup, the code and the mail happen after it (see {@link BackgroundWork}). Only an active
 * account with a confirmed address gets a code. Redeeming the code sets the password, ends every session of the
 * account and clears its lock, and does <em>not</em> sign anyone in: the person signs in with the new password
 * like any visitor. A code that fails the password policy is not used up.
 * </p>
 *
 * {@snippet :
 *
 * Publishers.await(recovery.forgot("m@example.org", Locale.ENGLISH));
 *
 * Publishers.await(recovery.reset(codeFromTheMail, newPassword, Locale.ENGLISH));
 * }
 *
 * @author Malcolm Rozé
 * @see    BackgroundWork
 * @since  0.9.0
 */
public final class PasswordRecovery {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The password policy and hashing. */
    private final NewPasswords passwords;

    /** The one-time codes. */
    private final OneTimeTokenService codes;

    /** Sends the mails. */
    private final AccountMailer mailer;

    /** Ends the sessions. */
    private final RefreshFamilies families;

    /** Runs the state-dependent part after the answer. */
    private final BackgroundWork background;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the recovery.
     *
     * @param directory the directory of accounts.
     * @param security  the password policy and hashing.
     * @param families  ends the sessions.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public PasswordRecovery(
        final AccountDirectory directory, final PasswordSecurity security, final RefreshFamilies families,
        final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.passwords = new NewPasswords(security.policy(), security.hashing());
        this.codes = support.getCodes();
        this.mailer = support.getMailer();
        this.families = Objects.requireNonNull(families, "families");
        this.background = support.getBackground();
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    /**
     * Mails a reset code to the account that holds the address, if there is one.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> accepted = recovery.forgot("m@example.org", Locale.ENGLISH);
     * }
     *
     * @param  email  the address.
     * @param  locale the language of the mail.
     * @return        a publisher completing once the request was accepted, whatever the address is.
     */
    public Flow.Publisher<Void> forgot(final String email, final Locale locale) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final String address = email.strip();

            if (!EmailAddresses.isPlausible(address)) {

                return Mono.error(new InvalidAccountRequestException(List.of(EmailAddresses.MESSAGE)));
            }
            background.start(ReactorFlow.toFlow(sendCode(address, locale)));
            return Mono.empty();
        }));
    }

    /**
     * Sets a new password with the mailed code.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = recovery.reset(codeFromTheMail, newPassword, Locale.ENGLISH);
     * }
     *
     * @param  code        the code as typed.
     * @param  newPassword the new password, exactly as typed.
     * @param  locale      the language of the notice mailed to the owner.
     * @return             a publisher completing once the password is set, failing with
     *                     {@link OneTimeTokenRefusedException} for any bad code and with
     *                     {@link InvalidAccountRequestException} when the password breaks the policy.
     */
    public Flow.Publisher<Void> reset(final String code, final String newPassword, final Locale locale) {

        return ReactorFlow.toFlow(codes.peek(code, OneTimePurpose.PASSWORD_RESET.name(), null)
            .flatMap(stored -> ReactorFlow.toMono(directory.findById(stored.accountId()))
                .filter(account -> account.status() == AccountStatus.ACTIVE)
                .switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new))
                .flatMap(account -> passwords.accept(newPassword, context(account))
                    .flatMap(hash -> codes.claim(stored).then(apply(account, hash, locale)))))
            .then());
    }

    private Mono<Void> sendCode(final String address, final Locale locale) {

        return ReactorFlow.toMono(directory.findByEmail(address))
            .filter(account -> account.status() == AccountStatus.ACTIVE && account.emailVerifiedAt() != null)
            .flatMap(account -> codes.issueUnlessRecent(account.id(), OneTimePurpose.PASSWORD_RESET, address)
                .doOnNext(code -> events.publish(AccountEventType.PASSWORD_RESET_REQUESTED, account.id()))
                .flatMap(code -> mailer.send(new AccountMail(AccountMailType.RESET_PASSWORD, address,
                    account.username(), code.secret(), code.validFor(), locale))))
            .then();
    }

    private Mono<Void> apply(final Account account, final String hash, final Locale locale) {

        final UUID accountId = account.id();

        return Lazily.mono(() -> directory.overwritePasswordHash(accountId, hash))
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new))
            .then(Lazily.mono(() -> families.endAll(accountId)))
            .then(codes.supersede(accountId, OneTimePurpose.PASSWORD_RESET))
            .doOnSuccess(done -> events.publish(AccountEventType.PASSWORD_RESET, accountId))
            .then(notice(account, locale));
    }

    private Mono<Void> notice(final Account account, final Locale locale) {

        if (account.email() == null) {

            return Mono.empty();
        }
        return Mono.fromRunnable(
            () -> background.start(ReactorFlow.toFlow(mailer.send(new AccountMail(AccountMailType.PASSWORD_WAS_RESET,
                account.email(), account.username(), null, null, locale)))));
    }

    private static List<String> context(final Account account) {

        return List.of(account.username(), Objects.toString(account.email(), ""));
    }
}
