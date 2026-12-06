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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.sql.Types;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionOperations;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;

/**
 * The account directory over the module's {@code local_account} table, for the blocking stack.
 *
 * <p>
 * The account row and its roles are written in one transaction. The lookups ignore letter case, and the unique
 * indexes behind them turn a clash of username or address into an {@link AccountConflictException}.
 * </p>
 *
 * {@snippet :
 *
 * AccountDirectory directory = new JdbcAccountDirectory(client, transactions, Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class JdbcAccountDirectory implements AccountDirectory {

    /** The longest a deletion waits for the lock all deletions share unless told otherwise. */
    private static final Duration DEFAULT_LOCK_TIMEOUT = Duration.ofSeconds(10);

    /** Runs the statements. */
    private final JdbcClient client;

    /** Reads one account with its roles. */
    private final JdbcAccountReads reads;

    /** Groups the account row and its roles. */
    private final TransactionOperations transactions;

    /** Stamps the creation time. */
    private final Clock clock;

    /** The longest a deletion waits for the lock all deletions share. */
    private final Duration lockTimeout;

    /**
     * Creates the directory.
     *
     * @param client       runs the statements.
     * @param transactions groups the account row and its roles.
     * @param clock        stamps the creation time.
     */
    public JdbcAccountDirectory(final JdbcClient client, final TransactionOperations transactions, final Clock clock) {

        this(client, transactions, clock, DEFAULT_LOCK_TIMEOUT);
    }

    /**
     * Creates the directory with its own bound on the wait for the deletion lock.
     *
     * @param client       runs the statements.
     * @param transactions groups the account row and its roles.
     * @param clock        stamps the creation time.
     * @param lockTimeout  the longest a deletion waits for the lock all deletions share, positive.
     */
    public JdbcAccountDirectory(
        final JdbcClient client, final TransactionOperations transactions, final Clock clock,
        final Duration lockTimeout) {

        this.client = Objects.requireNonNull(client, "client");
        this.reads = new JdbcAccountReads(client);
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lockTimeout = Objects.requireNonNull(lockTimeout, "lockTimeout");

        if (lockTimeout.isZero() || lockTimeout.isNegative()) {

            throw new IllegalArgumentException("the lock timeout must be positive but was " + lockTimeout);
        }
    }

    @Override
    public Flow.Publisher<Account> findById(final UUID id) {

        return BlockingPublishers.call(() -> reads.find(AccountSql.ACCOUNT_BY_ID, AccountSql.ID, id));
    }

    @Override
    public Flow.Publisher<Account> findByUsername(final String username) {

        return BlockingPublishers.call(() -> reads.find(AccountSql.ACCOUNT_BY_USERNAME, AccountSql.USERNAME, username));
    }

    @Override
    public Flow.Publisher<Account> findByEmail(final String email) {

        return BlockingPublishers.call(() -> reads.find(AccountSql.ACCOUNT_BY_EMAIL, AccountSql.EMAIL, email));
    }

    @Override
    public Flow.Publisher<Account> create(final NewAccount account) {

        return BlockingPublishers.call(() -> {

            final UUID id = UUID.randomUUID();
            final Instant now = clock.instant();

            try {

                transactions.executeWithoutResult(status -> insert(id, account, now));
            } catch (final DuplicateKeyException clash) {

                throw new AccountConflictException(clash);
            }
            return new Account(id, account.username(), account.email(), account.status(), account.passwordHash(),
                account.roles(), account.emailVerifiedAt());
        });
    }

    @Override
    public Flow.Publisher<Boolean> replacePasswordHash(
        final UUID id, final @Nullable String expected, final String replacement) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.REPLACE_HASH)
            .param("replacement", replacement)
            .param(AccountSql.ID, id)
            .param("expected", expected, Types.VARCHAR)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Long> count() {

        return BlockingPublishers.call(() -> client.sql(AccountSql.COUNT_ACCOUNTS).query(Long.class).single());
    }

    @Override
    public Flow.Publisher<Long> countActiveWithRole(final String role, final UUID excluding) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.COUNT_OTHER_ACTIVE_WITH_ROLE)
            .param(AccountSql.ROLE, role)
            .param(AccountSql.ID, excluding)
            .query(Long.class)
            .single());
    }

    @Override
    public Flow.Publisher<Void> changeUsername(final UUID id, final String username) {

        return BlockingPublishers.run(() -> {

            try {

                client.sql(AccountSql.UPDATE_USERNAME)
                    .param(AccountSql.USERNAME, username)
                    .param(AccountSql.ID, id)
                    .update();
            } catch (final DuplicateKeyException clash) {

                throw new AccountConflictException(clash);
            }
        });
    }

    @Override
    public Flow.Publisher<Void> changeEmail(final UUID id, final String email, final Instant verifiedAt) {

        return BlockingPublishers.run(() -> {

            try {

                client.sql(AccountSql.UPDATE_EMAIL)
                    .param(AccountSql.EMAIL, email)
                    .param(AccountSql.VERIFIED, AccountSql.toDatabase(verifiedAt))
                    .param(AccountSql.ID, id)
                    .update();
            } catch (final DuplicateKeyException clash) {

                throw new AccountConflictException(clash);
            }
        });
    }

    @Override
    public Flow.Publisher<Boolean> verifyEmail(final UUID id, final String email, final Instant verifiedAt) {

        return BlockingPublishers.call(() -> client.sql(AccountSql.VERIFY_EMAIL)
            .param(AccountSql.VERIFIED, AccountSql.toDatabase(verifiedAt))
            .param(AccountSql.ID, id)
            .param(AccountSql.EMAIL, email)
            .update()
            > 0);
    }

    @Override
    public Flow.Publisher<Boolean> overwritePasswordHash(final UUID id, final String hash) {

        return BlockingPublishers.call(
            () -> client.sql(AccountSql.OVERWRITE_HASH).param(AccountSql.HASH, hash).param(AccountSql.ID, id).update()
                > 0);
    }

    @Override
    public Flow.Publisher<Boolean> delete(final UUID id) {

        return BlockingPublishers
            .call(() -> client.sql(AccountSql.DELETE_ACCOUNT).param(AccountSql.ID, id).update() > 0);
    }

    @Override
    public Flow.Publisher<Account> lockForDeletion(final UUID id) {

        return BlockingPublishers.call(() -> JdbcDeletionLock.holding(client, lockTimeout,
            () -> reads.find(AccountSql.LOCK_ACCOUNT, AccountSql.ID, id)));
    }

    private void insert(final UUID id, final NewAccount account, final Instant now) {

        client.sql(AccountSql.INSERT_ACCOUNT)
            .param(AccountSql.ID, id)
            .param(AccountSql.USERNAME, account.username())
            .param(AccountSql.EMAIL, account.email(), Types.VARCHAR)
            .param(AccountSql.STATUS, account.status().name())
            .param(AccountSql.HASH, account.passwordHash(), Types.VARCHAR)
            .param(AccountSql.VERIFIED, AccountRow.column(account.emailVerifiedAt()), Types.TIMESTAMP_WITH_TIMEZONE)
            .param(AccountSql.CREATED, AccountSql.toDatabase(now))
            .update();
        account.roles()
            .forEach(role -> client.sql(AccountSql.INSERT_ROLE)
                .param(AccountSql.ID, id)
                .param(AccountSql.ROLE, role)
                .update());
    }
}
