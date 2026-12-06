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
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.BootstrapAdministrator;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Creates the first administrator from configuration, only while there are no accounts.
 *
 * <p>
 * The gate is the account table being empty, not the username being free: keying it on the username recreates the
 * administrator whenever it was renamed or deleted though other administrators exist. The account is active and
 * needs no mail. Its password must meet the same {@link PasswordPolicy} as every other account's: {@link #validate}
 * fails start-up when it does not, naming the rule and never the password. Two instances starting together both
 * see an empty table; the unique username lets one win, and the other's conflict is not an error.
 * </p>
 *
 * {@snippet :
 *
 * bootstrap.validate();
 *
 * Flow.Publisher<Boolean> created = bootstrap.run();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountBootstrap {

    /** Finds out whether there are accounts, and creates the administrator. */
    private final AccountDirectory directory;

    /** Hashes the administrator's password. */
    private final PasswordHashing hashing;

    /** Judges the administrator's password. */
    private final PasswordPolicy passwordPolicy;

    /** Names the administrator. */
    private final AccountPolicy accountPolicy;

    /** Stamps the confirmation of the address. */
    private final Clock clock;

    /** Reports what happened. */
    private final AccountEventPublisher events;

    /**
     * Creates the bootstrap.
     *
     * @param directory      finds out whether there are accounts, and creates the administrator.
     * @param hashing        hashes the administrator's password.
     * @param passwordPolicy judges the administrator's password.
     * @param accountPolicy  names the administrator.
     * @param clock          stamps the confirmation of the address.
     * @param events         the application's listener.
     */
    public AccountBootstrap(
        final AccountDirectory directory, final PasswordHashing hashing, final PasswordPolicy passwordPolicy,
        final AccountPolicy accountPolicy, final Clock clock, final AccountEvents events) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.hashing = Objects.requireNonNull(hashing, "hashing");
        this.passwordPolicy = Objects.requireNonNull(passwordPolicy, "passwordPolicy");
        this.accountPolicy = Objects.requireNonNull(accountPolicy, "accountPolicy");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = new AccountEventPublisher(events, clock);
    }

    /**
     * Fails when the configured administrator cannot be created.
     *
     * @throws IllegalStateException naming the broken rule, when the username or the password is not acceptable.
     */
    public void validate() {

        accountPolicy.bootstrapAdministrator().ifPresent(administrator -> {

            accountPolicy.usernameViolation(administrator.username()).ifPresent(reason -> {

                throw new IllegalStateException("The bootstrap administrator's username is not acceptable: " + reason);
            });
            final List<PasswordPolicy.Violation> violations = passwordPolicy.violations(administrator.password(),
                List.of(administrator.username(), Objects.toString(administrator.email(), "")));

            if (!violations.isEmpty()) {

                throw new IllegalStateException("The bootstrap administrator's password does not meet the policy every "
                    + "other account is held to: "
                    + violations.stream().map(PasswordPolicy.Violation::message).toList());
            }
        });
    }

    /**
     * Creates the administrator when it is configured and there are no accounts.
     *
     * @return a publisher emitting {@code true} when the administrator was created and {@code false} when nothing
     *         was configured, accounts exist or another instance created it first.
     */
    public Flow.Publisher<Boolean> run() {

        final BootstrapAdministrator administrator = accountPolicy.bootstrapAdministrator().orElse(null);

        if (administrator == null) {

            return ReactorFlow.toFlow(Mono.just(Boolean.FALSE));
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(directory.count())
            .filter(count -> count == 0L)
            .flatMap(empty -> create(administrator))
            .defaultIfEmpty(Boolean.FALSE));
    }

    private Mono<Boolean> create(final BootstrapAdministrator administrator) {

        final Instant now = clock.instant();

        return Mono.fromCallable(() -> hashing.encode(administrator.password()))
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap(hash -> ReactorFlow
                .toMono(directory.create(new NewAccount(administrator.username(), administrator.email(),
                    AccountStatus.ACTIVE, hash, administrator.roles(), emailConfirmedAt(administrator, now)))))
            .doOnNext(created -> events.publish(AccountEventType.ADMINISTRATOR_BOOTSTRAPPED, created.id()))
            .thenReturn(Boolean.TRUE)
            .onErrorReturn(AccountConflictException.class, Boolean.FALSE);
    }

    private static @Nullable Instant emailConfirmedAt(final BootstrapAdministrator administrator, final Instant now) {

        if (administrator.email() == null) {

            return null;
        }
        return now;
    }
}
