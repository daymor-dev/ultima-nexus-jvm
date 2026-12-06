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

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * An account directory in memory, with the conditional hash replacement the real stores do in SQL.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class InMemoryAccounts implements AccountDirectory {

    /** The accounts by identifier. */
    private final Map<UUID, Account> accounts = new ConcurrentHashMap<>();

    /** Makes the check for a taken username and the insert one step. */
    private final ReentrantLock creation = new ReentrantLock();

    Account put(final Account account) {

        accounts.put(account.id(), account);
        return account;
    }

    Account get(final UUID id) {

        return Objects.requireNonNull(accounts.get(id));
    }

    int size() {

        return accounts.size();
    }

    @Override
    public Flow.Publisher<Account> findById(final UUID id) {

        return ReactorFlow.toFlow(Mono.justOrEmpty(accounts.get(id)));
    }

    @Override
    public Flow.Publisher<Account> findByUsername(final String username) {

        return ReactorFlow.toFlow(Mono.justOrEmpty(
            accounts.values().stream().filter(account -> account.username().equalsIgnoreCase(username)).findFirst()));
    }

    @Override
    public Flow.Publisher<Account> findByEmail(final String email) {

        return ReactorFlow.toFlow(Mono.justOrEmpty(accounts.values()
            .stream()
            .filter(account -> account.email() != null && account.email().equalsIgnoreCase(email))
            .findFirst()));
    }

    @Override
    public Flow.Publisher<Account> create(final NewAccount account) {

        return ReactorFlow.toFlow(Mono.fromCallable(() -> insert(account)));
    }

    private static Account confirm(
        final Account current, final String email, final Instant verifiedAt, final AtomicBoolean confirmed) {

        if (current.email() == null || !current.email().equalsIgnoreCase(email)) {

            return current;
        }
        confirmed.set(true);
        AccountStatus status = current.status();

        if (status == AccountStatus.PENDING) {

            status = AccountStatus.ACTIVE;
        }
        return new Account(current.id(), current.username(), current.email(), status, current.passwordHash(),
            current.roles(), verifiedAt);
    }

    private
        void replaceIdentifier(final UUID id, final Predicate<Account> clashes, final UnaryOperator<Account> change) {

        creation.lock();

        try {

            if (accounts.values().stream().anyMatch(other -> !other.id().equals(id) && clashes.test(other))) {

                throw new AccountConflictException();
            }
            accounts.computeIfPresent(id, (key, current) -> change.apply(current));
        } finally {

            creation.unlock();
        }
    }

    private Account insert(final NewAccount account) {

        creation.lock();

        try {

            final boolean taken = accounts.values()
                .stream()
                .anyMatch(existing -> existing.username().equalsIgnoreCase(account.username())
                    || existing.email() != null && existing.email().equalsIgnoreCase(account.email()));

            if (taken) {

                throw new AccountConflictException();
            }
            return put(new Account(UUID.randomUUID(), account.username(), account.email(), account.status(),
                account.passwordHash(), account.roles(), account.emailVerifiedAt()));
        } finally {

            creation.unlock();
        }
    }

    @Override
    public Flow.Publisher<Boolean> replacePasswordHash(
        final UUID id, final @Nullable String expected, final String replacement) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean replaced = new AtomicBoolean();

            accounts.computeIfPresent(id, (key, current) -> {

                if (!Objects.equals(current.passwordHash(), expected)) {

                    return current;
                }
                replaced.set(true);
                return new Account(current.id(), current.username(), current.email(), current.status(), replacement,
                    current.roles(), current.emailVerifiedAt());
            });
            return replaced.get();
        }));
    }

    @Override
    public Flow.Publisher<Long> countActiveWithRole(final String role, final UUID excluding) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> accounts.values()
            .stream()
            .filter(other -> !other.id().equals(excluding)
                && other.status() == AccountStatus.ACTIVE
                && other.roles().contains(role))
            .count()));
    }

    @Override
    public Flow.Publisher<Long> count() {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> (long) accounts.size()));
    }

    @Override
    public Flow.Publisher<Void> changeUsername(final UUID id, final String username) {

        return ReactorFlow
            .toFlow(Mono.fromRunnable(() -> replaceIdentifier(id, other -> other.username().equalsIgnoreCase(username),
                current -> new Account(current.id(), username, current.email(), current.status(),
                    current.passwordHash(), current.roles(), current.emailVerifiedAt()))));
    }

    @Override
    public Flow.Publisher<Void> changeEmail(final UUID id, final String email, final Instant verifiedAt) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> replaceIdentifier(id,
            other -> email.equalsIgnoreCase(other.email()), current -> new Account(current.id(), current.username(),
                email, current.status(), current.passwordHash(), current.roles(), verifiedAt))));
    }

    @Override
    public Flow.Publisher<Boolean> verifyEmail(final UUID id, final String email, final Instant verifiedAt) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean confirmed = new AtomicBoolean();
            accounts.computeIfPresent(id, (key, current) -> confirm(current, email, verifiedAt, confirmed));
            return confirmed.get();
        }));
    }

    @Override
    public Flow.Publisher<Boolean> overwritePasswordHash(final UUID id, final String hash) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final AtomicBoolean set = new AtomicBoolean();

            accounts.computeIfPresent(id, (key, current) -> {

                set.set(true);
                return new Account(current.id(), current.username(), current.email(), current.status(), hash,
                    current.roles(), current.emailVerifiedAt());
            });
            return set.get();
        }));
    }

    @Override
    public Flow.Publisher<Account> lockForDeletion(final UUID id) {

        return findById(id);
    }

    @Override
    public Flow.Publisher<Boolean> delete(final UUID id) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> accounts.remove(id) != null));
    }
}
