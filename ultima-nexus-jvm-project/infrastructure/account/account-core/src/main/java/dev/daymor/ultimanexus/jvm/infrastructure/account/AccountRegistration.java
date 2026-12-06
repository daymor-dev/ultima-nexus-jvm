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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegistrationClosedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Registers accounts and confirms their addresses.
 *
 * <p>
 * Registration does not tell the caller whether the address or the username is already in use. Once the request
 * is valid and the password hashed, the answer is the same for everyone, and the rest happens afterwards (see
 * {@link BackgroundWork}): a new address gets a confirmation code; an address that already has an account gets a
 * mail telling its owner so; a taken username gets a mail to the address submitted, which its owner can read.
 * What is refused openly is only what does not depend on stored state: closed registration, a username of the
 * wrong shape, an address that is not one, a password the policy refuses.
 * </p>
 *
 * <p>
 * An account that never confirmed its address is replaced when the same address registers again, and its username
 * is released once its code has expired, so an address or a name cannot be held by someone who cannot read the
 * mail.
 * </p>
 *
 * {@snippet :
 *
 * Publishers.await(registration.register(new RegisterRequest("malcolm", "m@example.org", password, Locale.ENGLISH)));
 * }
 *
 * @author Malcolm Rozé
 * @see    BackgroundWork
 * @since  0.9.0
 */
public final class AccountRegistration {

    /** The directory of accounts. */
    private final AccountDirectory directory;

    /** The password policy and hashing. */
    private final NewPasswords passwords;

    /** The one-time codes. */
    private final OneTimeTokenService codes;

    /** Sends the mails. */
    private final AccountMailer mailer;

    /** What the application decides about accounts. */
    private final AccountPolicy policy;

    /** Runs the state-dependent part after the answer. */
    private final BackgroundWork background;

    /** The clock. */
    private final Clock clock;

    /** The audit hook. */
    private final AccountEventPublisher events;

    /**
     * Creates the registration.
     *
     * @param directory the directory of accounts.
     * @param security  the password policy and hashing.
     * @param policy    what the application decides about accounts.
     * @param support   the codes, the mails, the background runner, the clock and the audit hook.
     */
    public AccountRegistration(
        final AccountDirectory directory, final PasswordSecurity security, final AccountPolicy policy,
        final FlowSupport support) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.passwords = new NewPasswords(security.policy(), security.hashing());
        this.codes = support.getCodes();
        this.mailer = support.getMailer();
        this.policy = Objects.requireNonNull(policy, "policy");
        this.background = support.getBackground();
        this.clock = support.getClock();
        this.events = new AccountEventPublisher(support.getEvents(), support.getClock());
    }

    /**
     * Registers an account and mails the confirmation code.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> accepted = registration.register(request);
     * }
     *
     * @param  request what the person submitted.
     * @return         a publisher completing once the request was accepted, whatever the address is; failing with
     *                 {@link RegistrationClosedException} or {@link InvalidAccountRequestException} for what does
     *                 not depend on stored state.
     */
    public Flow.Publisher<Void> register(final RegisterRequest request) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            if (!policy.registrationOpen()) {

                return Mono.error(new RegistrationClosedException());
            }
            final String email = request.email().strip();
            final List<String> reasons = reasonsAgainst(request, email);

            if (!reasons.isEmpty()) {

                return Mono.error(new InvalidAccountRequestException(reasons));
            }
            return passwords.hash(request.password())
                .doOnNext(hash -> background.start(ReactorFlow.toFlow(proceed(request, email, hash))))
                .then();
        }));
    }

    /**
     * Confirms an address with the code mailed to it, and activates the account that waited for it.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> confirmed = registration.verifyEmail(codeFromTheMail);
     * }
     *
     * @param  code the code as typed.
     * @return      a publisher completing once confirmed, or failing with {@link OneTimeTokenRefusedException}.
     */
    public Flow.Publisher<Void> verifyEmail(final String code) {

        return ReactorFlow.toFlow(
            codes.peek(code, OneTimePurpose.EMAIL_VERIFICATION.name(), null).flatMap(codes::claim).flatMap(stored -> {

                if (stored.email() == null) {

                    return Mono.<Boolean>error(new OneTimeTokenRefusedException());
                }
                return ReactorFlow.toMono(directory.verifyEmail(stored.accountId(), stored.email(), clock.instant()))
                    .doOnNext(confirmed -> {

                        if (confirmed) {

                            events.publish(AccountEventType.EMAIL_VERIFIED, stored.accountId());
                        }
                    });
            }).filter(Boolean::booleanValue).switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new)).then());
    }

    /**
     * Mails a new confirmation code to an address that waits for one.
     *
     * <p>
     * Says nothing about whether the address waits: the answer is the same for every address, and a request inside
     * the resend interval sends nothing.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> accepted = registration.resendVerification("m@example.org", Locale.ENGLISH);
     * }
     *
     * @param  email  the address.
     * @param  locale the language of the mail.
     * @return        a publisher completing once the request was accepted.
     */
    public Flow.Publisher<Void> resendVerification(final String email, final Locale locale) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final String address = email.strip();

            if (!EmailAddresses.isPlausible(address)) {

                return Mono.error(new InvalidAccountRequestException(List.of(EmailAddresses.MESSAGE)));
            }
            background.start(ReactorFlow.toFlow(resend(address, locale)));
            return Mono.empty();
        }));
    }

    private List<String> reasonsAgainst(final RegisterRequest request, final String email) {

        final List<String> reasons = new ArrayList<>();
        policy.usernameViolation(request.username()).ifPresent(reasons::add);

        if (!EmailAddresses.isPlausible(email)) {

            reasons.add(EmailAddresses.MESSAGE);
        }
        reasons.addAll(passwords.reasons(request.password(), List.of(request.username(), email)));
        return reasons;
    }

    private Mono<Void> resend(final String address, final Locale locale) {

        return ReactorFlow.toMono(directory.findByEmail(address))
            .filter(account -> account.status() == AccountStatus.PENDING)
            .flatMap(account -> codes.issueUnlessRecent(account.id(), OneTimePurpose.EMAIL_VERIFICATION, address)
                .flatMap(code -> mailer.send(verification(account, address, code, locale))))
            .then();
    }

    private Mono<Void> proceed(final RegisterRequest request, final String email, final String hash) {

        return pendingOwnerReplaced(email).then(Lazily.mono(() -> directory.findByEmail(email)))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(owner -> {

                if (owner.isPresent()) {

                    return mailer.send(new AccountMail(AccountMailType.ADDRESS_ALREADY_REGISTERED,
                        Objects.requireNonNullElse(owner.get().email(), email), owner.get().username(), null, null,
                        request.locale()));
                }
                return createUnlessNameTaken(request, email, hash);
            })
            .onErrorResume(AccountConflictException.class, conflict -> Mono.empty());
    }

    private Mono<Void> pendingOwnerReplaced(final String email) {

        return ReactorFlow.toMono(directory.findByEmail(email))
            .filter(owner -> owner.status() == AccountStatus.PENDING)
            .flatMap(this::remove)
            .then();
    }

    private Mono<Void> createUnlessNameTaken(final RegisterRequest request, final String email, final String hash) {

        return ReactorFlow.toMono(directory.findByUsername(request.username()))
            .flatMap(this::releaseIfStale)
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(holder -> {

                if (holder.isPresent()) {

                    return mailer.send(new AccountMail(AccountMailType.USERNAME_UNAVAILABLE, email, null, null, null,
                        request.locale()));
                }
                return create(request, email, hash);
            });
    }

    private Mono<Account> releaseIfStale(final Account holder) {

        if (holder.status() != AccountStatus.PENDING) {

            return Mono.just(holder);
        }
        return codes.confirmationPending(holder.id(), OneTimePurpose.EMAIL_VERIFICATION).flatMap(live -> {

            if (live) {

                return Mono.just(holder);
            }
            return remove(holder).then(Mono.empty());
        });
    }

    private Mono<Void> remove(final Account pending) {

        return codes.deleteAllOf(pending.id()).then(Lazily.mono(() -> directory.delete(pending.id()))).then();
    }

    private Mono<Void> create(final RegisterRequest request, final String email, final String hash) {

        return ReactorFlow
            .toMono(directory.create(
                new NewAccount(request.username(), email, AccountStatus.PENDING, hash, policy.defaultRoles(), null)))
            .doOnNext(account -> events.publish(AccountEventType.ACCOUNT_REGISTERED, account.id()))
            .flatMap(account -> codes.issueOf(account.id(), OneTimePurpose.EMAIL_VERIFICATION, email)
                .flatMap(code -> mailer.send(verification(account, email, code, request.locale()))));
    }

    private AccountMail verification(
        final Account account, final String address, final IssuedCode code, final Locale locale) {

        return new AccountMail(AccountMailType.VERIFY_EMAIL, address, account.username(), code.secret(),
            code.validFor(), locale);
    }
}
