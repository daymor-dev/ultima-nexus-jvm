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

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Changes the username and the address of a signed-in account.
 *
 * <p>
 * Each change asks for proof first: the current password (which counts towards the sign-in backoff) or a sign-in
 * recent enough. A new address is confirmed with a code sent to <em>it</em>; the old address is told, with a code
 * that reverts the change and ends every session, and the reset and change codes already mailed to the old address
 * stop working. Asking to change to an address that already has an account looks the same as any other request: the
 * owner of that address is mailed and nothing changes.
 * </p>
 *
 * {@snippet :
 *
 * Publishers.await(changes.requestEmailChange(accountId, claims, password, "new@example.org", Locale.ENGLISH));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class IdentifierChanges {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The one-time codes. */
    private final OneTimeTokenService codes;

    /** Sends the mails. */
    private final AccountMailer mailer;

    /** Ends the sessions. */
    private final RefreshFamilies families;

    /** The proof a sensitive action asks for. */
    private final SensitiveAction sensitive;

    /** What the application decides about accounts. */
    private final AccountPolicy policy;

    /** Runs the state-dependent part after the answer. */
    private final BackgroundWork background;

    /** The clock. */
    private final Clock clock;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the changes.
     *
     * @param directory the directory of accounts.
     * @param proof     the services that prove the owner's presence and end the sessions.
     * @param policy    what the application decides about accounts.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public IdentifierChanges(
        final AccountDirectory directory, final Proof proof, final AccountPolicy policy, final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.codes = support.getCodes();
        this.mailer = support.getMailer();
        this.families = proof.getFamilies();
        this.sensitive = new SensitiveAction(directory, proof.getSignIn(), proof.getStepUp());
        this.policy = Objects.requireNonNull(policy, "policy");
        this.background = support.getBackground();
        this.clock = support.getClock();
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    /**
     * Changes the username.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = changes.changeUsername(accountId, claims, currentPassword, "malcolm2");
     * }
     *
     * @param  accountId       the signed-in account.
     * @param  claims          the claims of its access token.
     * @param  currentPassword the password in force, or {@code null} to rely on a recent sign-in.
     * @param  username        the new username.
     * @return                 a publisher completing once changed, failing with {@link AccountConflictException}
     *                         when the name is taken.
     */
    public Flow.Publisher<Void> changeUsername(
        final UUID accountId, final Map<String, Object> claims, final @Nullable String currentPassword,
        final String username) {

        return ReactorFlow.toFlow(sensitive.prove(accountId, claims, currentPassword).flatMap(account -> {

            final Optional<String> violation = policy.usernameViolation(username);

            if (violation.isPresent()) {

                return Mono.<Void>error(new InvalidAccountRequestException(List.of(violation.get())));
            }
            return ReactorFlow.toMono(directory.changeUsername(account.id(), username))
                .doOnSuccess(done -> events.publish(AccountEventType.USERNAME_CHANGED, account.id()));
        }));
    }

    /**
     * Starts a change of address: a code goes to the new address.
     *
     * <p>
     * The answer is the same whether or not another account has the new address; in that case its owner is mailed
     * and nothing is changed.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> accepted = changes.requestEmailChange(accountId, claims, password, "n@example.org", locale);
     * }
     *
     * @param  accountId       the signed-in account.
     * @param  claims          the claims of its access token.
     * @param  currentPassword the password in force, or {@code null} to rely on a recent sign-in.
     * @param  newEmail        the new address.
     * @param  locale          the language of the mails.
     * @return                 a publisher completing once the request was accepted.
     */
    public Flow.Publisher<Void> requestEmailChange(
        final UUID accountId, final Map<String, Object> claims, final @Nullable String currentPassword,
        final String newEmail, final Locale locale) {

        return ReactorFlow.toFlow(sensitive.prove(accountId, claims, currentPassword).flatMap(account -> {

            final String address = newEmail.strip();

            if (!EmailAddresses.isPlausible(address)) {

                return Mono.<Void>error(new InvalidAccountRequestException(List.of(EmailAddresses.MESSAGE)));
            }

            if (address.equalsIgnoreCase(account.email())) {

                return Mono.<Void>error(
                    new InvalidAccountRequestException(List.of("This is already the email address of the account.")));
            }
            background.start(ReactorFlow.toFlow(offerChange(account, address, locale)));
            return Mono.<Void>empty();
        }));
    }

    /**
     * Completes a change of address with the code sent to the new address.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = changes.confirmEmailChange(accountId, codeFromTheMail, Locale.ENGLISH);
     * }
     *
     * @param  accountId the signed-in account.
     * @param  code      the code as typed.
     * @param  locale    the language of the notice to the old address.
     * @return           a publisher completing once the address is changed.
     */
    public Flow.Publisher<Void> confirmEmailChange(final UUID accountId, final String code, final Locale locale) {

        return ReactorFlow.toFlow(codes.peek(code, OneTimePurpose.EMAIL_CHANGE.name(), accountId)
            .flatMap(codes::claim)
            .flatMap(stored -> ReactorFlow.toMono(directory.findById(accountId))
                .switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new))
                .flatMap(account -> moveAddress(account, stored, locale))));
    }

    /**
     * Reverts a change of address that its owner did not make, and ends every session.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> reverted = changes.reportEmailChange(codeFromTheNotice);
     * }
     *
     * @param  code the code from the notice sent to the old address.
     * @return      a publisher completing once the old address is back and every session has ended.
     */
    public Flow.Publisher<Void> reportEmailChange(final String code) {

        return ReactorFlow.toFlow(
            codes.peek(code, OneTimePurpose.EMAIL_CHANGE_REPORT.name(), null).flatMap(codes::claim).flatMap(stored -> {

                final String previous = stored.email();

                if (previous == null) {

                    return Mono.<Void>error(new OneTimeTokenRefusedException());
                }
                return Lazily.mono(() -> directory.changeEmail(stored.accountId(), previous, clock.instant()))
                    .onErrorMap(AccountConflictException.class, clash -> new OneTimeTokenRefusedException())
                    .then(Lazily.mono(() -> families.endAll(stored.accountId())))
                    .then(codes.supersede(stored.accountId(), OneTimePurpose.EMAIL_CHANGE))
                    .then(codes.supersede(stored.accountId(), OneTimePurpose.PASSWORD_RESET))
                    .doOnSuccess(done -> events.publish(AccountEventType.EMAIL_CHANGE_REPORTED, stored.accountId()));
            }));
    }

    private Mono<Void> offerChange(final Account account, final String address, final Locale locale) {

        return ReactorFlow.toMono(directory.findByEmail(address))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(owner -> {

                if (owner.isPresent()) {

                    return mailer.send(new AccountMail(AccountMailType.ADDRESS_ALREADY_REGISTERED, address,
                        owner.get().username(), null, null, locale));
                }
                return codes.issueOf(account.id(), OneTimePurpose.EMAIL_CHANGE, address)
                    .doOnNext(code -> events.publish(AccountEventType.EMAIL_CHANGE_REQUESTED, account.id()))
                    .flatMap(code -> mailer.send(new AccountMail(AccountMailType.CONFIRM_NEW_EMAIL, address,
                        account.username(), code.secret(), code.validFor(), locale)))
                    .then(Mono.defer(() -> tellCurrentAddress(account, locale)));
            });
    }

    // Tells the address the account holds now, which is the owner's, that a change was asked for.
    private Mono<Void> tellCurrentAddress(final Account account, final Locale locale) {

        final String current = account.email();

        if (current == null) {

            return Mono.empty();
        }
        return mailer.send(
            new AccountMail(AccountMailType.EMAIL_CHANGE_REQUESTED, current, account.username(), null, null, locale));
    }

    private Mono<Void> moveAddress(final Account account, final StoredOneTimeToken stored, final Locale locale) {

        final String address = stored.email();

        if (address == null) {

            return Mono.error(new OneTimeTokenRefusedException());
        }
        final String previous = account.email();

        return Lazily.mono(() -> directory.changeEmail(account.id(), address, clock.instant()))
            .onErrorMap(AccountConflictException.class, clash -> new OneTimeTokenRefusedException())
            .then(codes.supersede(account.id(), OneTimePurpose.PASSWORD_RESET))
            .then(codes.supersede(account.id(), OneTimePurpose.PASSWORD_CHANGE))
            .then(Mono.defer(() -> reportOffer(account, previous, locale)))
            .doOnSuccess(done -> events.publish(AccountEventType.EMAIL_CHANGED, account.id()));
    }

    private Mono<Void> reportOffer(final Account account, final @Nullable String previous, final Locale locale) {

        if (previous == null) {

            return Mono.empty();
        }
        return codes.issueOf(account.id(), OneTimePurpose.EMAIL_CHANGE_REPORT, previous)
            .doOnNext(code -> background
                .start(ReactorFlow.toFlow(mailer.send(new AccountMail(AccountMailType.EMAIL_WAS_CHANGED, previous,
                    account.username(), code.secret(), code.validFor(), locale)))))
            .then();
    }
}
