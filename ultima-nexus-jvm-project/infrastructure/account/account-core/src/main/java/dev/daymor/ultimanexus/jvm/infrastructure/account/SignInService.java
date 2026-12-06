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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Decides whether a submitted password signs an account in.
 *
 * <p>
 * Every refusal is the same {@link SignInRefusedException}: an unknown username, a wrong password, a locked account,
 * a disabled one and an unconfirmed address answer identically, because any difference lets a caller learn who has
 * an account. Each attempt, whatever the cause, pays one Argon2id verification: for an unknown username, a locked
 * account or an account without a password it is checked against a dummy hash generated at start-up with the
 * configured cost, so no cause answers measurably faster than another.
 * </p>
 *
 * <p>
 * Repeated failures lock the account with exponential backoff ({@link Backoff}): the counter is on the account, not
 * on the address, and the lock is never permanent. While locked, further attempts neither count nor extend the lock,
 * so a stranger cannot hold an account locked beyond the cap. A reset of the password releases the lock
 * ({@link #releaseBackoff}). The backoff does not stop credential stuffing, which makes one attempt per account; the
 * per-address rate limit on the sign-in route does.
 * </p>
 *
 * <p>
 * A successful sign-in replaces a hash whose cost is below the configured one, or of an older algorithm, with a
 * current one. The replacement is conditional on the hash being unchanged, so it never undoes a password change that
 * landed in between, and a failure to store it never fails the sign-in.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TokenResponse> pair = signIn.signIn(new SignInRequest("malcolm", submitted));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SignInService {

    /** Reports an opportunistic rehash that could not be stored. */
    private static final System.Logger LOGGER = System.getLogger(SignInService.class.getName());

    /** Finds the account and stores a replaced hash. */
    private final AccountDirectory directory;

    /** Keeps the failure counter and the lock. */
    private final SignInStates states;

    /** Checks the password. */
    private final PasswordHashing hashing;

    /** Opens the session of an accepted sign-in. */
    private final RefreshFamilies families;

    /** Gives the backoff. */
    private final AccountSettings settings;

    /** Stamps locks and events. */
    private final Clock clock;

    /** Reports what happened. */
    private final AccountEventPublisher events;

    /**
     * Creates the service.
     *
     * @param directory finds the account and stores a replaced hash.
     * @param states    keeps the failure counter and the lock.
     * @param hashing   checks the password.
     * @param families  opens the session of an accepted sign-in.
     * @param settings  gives the backoff.
     * @param clock     stamps locks and events.
     * @param events    the application's listener.
     */
    public SignInService(
        final AccountDirectory directory, final SignInStates states, final PasswordHashing hashing,
        final RefreshFamilies families, final AccountSettings settings, final Clock clock, final AccountEvents events) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.states = Objects.requireNonNull(states, "states");
        this.hashing = Objects.requireNonNull(hashing, "hashing");
        this.families = Objects.requireNonNull(families, "families");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = new AccountEventPublisher(events, clock);
    }

    /**
     * Authenticates a username and password and opens a session.
     *
     * @param  request the submitted credentials.
     * @return         a publisher emitting the first token pair, or failing with {@link SignInRefusedException}.
     */
    public Flow.Publisher<TokenResponse> signIn(final SignInRequest request) {

        return ReactorFlow
            .toFlow(check(ReactorFlow.toMono(directory.findByUsername(request.username())), request.password())
                .flatMap(account -> ReactorFlow.toMono(families.open(account))));
    }

    /**
     * Proves that a signed-in account still knows its password.
     *
     * <p>
     * What a change to the account's identity or credentials demands before it is made: a session token proves only
     * that a device was once signed in. It goes through the same verification as a sign-in, so a wrong password here
     * counts towards the same backoff; otherwise a stolen session would be an unthrottled oracle for the password.
     * </p>
     *
     * @param  accountId the signed-in account, as its token names it.
     * @param  password  the password it was asked for.
     * @return           a publisher emitting the account, or failing with {@link SignInRefusedException}.
     */
    public Flow.Publisher<Account> verifyPassword(final UUID accountId, final String password) {

        return ReactorFlow.toFlow(check(ReactorFlow.toMono(directory.findById(accountId)), password));
    }

    /**
     * Clears the failure counter and the lock, for a credential reset that must work while the account is locked.
     *
     * @param  accountId the account.
     * @return           a publisher completing once the state is cleared.
     */
    public Flow.Publisher<Void> releaseBackoff(final UUID accountId) {

        return states.clearFailures(accountId);
    }

    private Mono<Account> check(final Mono<Account> lookup, final String submitted) {

        return lookup.map(Optional::of).defaultIfEmpty(Optional.empty()).flatMap(found -> {

            final String stored = found.map(Account::passwordHash).orElseGet(hashing::dummyHash);
            final Mono<Boolean> correct = verify(submitted, stored);

            if (found.isEmpty()) {

                return correct.then(refusal(null));
            }
            final Account account = found.get();

            return ReactorFlow.toMono(states.current(account.id()))
                .flatMap(state -> correct
                    .flatMap(matches -> decide(account, state, submitted, matches && account.hasPassword())));
        });
    }

    private Mono<Account> decide(
        final Account account, final SignInState state, final String submitted, final boolean correct) {

        final Instant now = clock.instant();

        if (state.isLockedAt(now) || correct && account.status() != AccountStatus.ACTIVE) {

            return refusal(account.id());
        }

        if (!correct) {

            return recordFailure(account, now);
        }
        return clearIfNeeded(account, state).then(rehashIfNeeded(account, submitted))
            .thenReturn(account)
            .doOnSuccess(accepted -> events.publish(AccountEventType.SIGN_IN_SUCCEEDED, account.id()));
    }

    private Mono<Account> recordFailure(final Account account, final Instant now) {

        return ReactorFlow.toMono(states.incrementFailures(account.id())).flatMap(failures -> {

            final Duration lock = settings.backoff().lockAfter(failures);

            if (lock.isZero()) {

                return refusal(account.id());
            }
            return ReactorFlow.toMono(states.lockUntil(account.id(), now.plus(lock)))
                .then(Mono.fromRunnable(() -> events.publish(AccountEventType.ACCOUNT_LOCKED, account.id())))
                .then(refusal(account.id()));
        });
    }

    private Mono<Void> clearIfNeeded(final Account account, final SignInState state) {

        if (state.failedAttempts() == 0 && state.lockedUntil() == null) {

            return Mono.empty();
        }
        return ReactorFlow.toMono(states.clearFailures(account.id())).then();
    }

    private Mono<Void> rehashIfNeeded(final Account account, final String submitted) {

        final String stored = account.passwordHash();

        if (stored == null || !hashing.needsRehash(stored)) {

            return Mono.empty();
        }
        return Mono.fromCallable(() -> hashing.encode(submitted))
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap(
                replacement -> ReactorFlow.toMono(directory.replacePasswordHash(account.id(), stored, replacement)))
            .filter(Boolean::booleanValue)
            .doOnNext(replaced -> events.publish(AccountEventType.PASSWORD_REHASHED, account.id()))
            .onErrorResume(failure -> {

                LOGGER.log(System.Logger.Level.WARNING,
                    "The password hash of an account could not be upgraded; it stays as it was.", failure);
                return Mono.empty();
            })
            .then();
    }

    private Mono<Boolean> verify(final String submitted, final String stored) {

        if (submitted.length() > PasswordPolicy.MAX_LENGTH) {

            return Mono.just(Boolean.FALSE);
        }
        return Mono.fromCallable(() -> hashing.matches(submitted, stored)).subscribeOn(Schedulers.boundedElastic());
    }

    private Mono<Account> refusal(final @Nullable UUID accountId) {

        return Mono.error(() -> {

            events.publish(AccountEventType.SIGN_IN_FAILED, accountId);
            return new SignInRefusedException();
        });
    }
}
