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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Flow;

import io.r2dbc.spi.Readable;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.NewAccount;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The account directory over the module's {@code local_account} table, for the reactive stack.
 *
 * <p>
 * The account row and its roles are written in one transaction. The lookups ignore letter case, and the unique
 * indexes behind them turn a clash of username or address into an {@link AccountConflictException}.
 * </p>
 *
 * {@snippet :
 *
 * AccountDirectory directory = new R2dbcAccountDirectory(client, transactions, Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcAccountDirectory implements AccountDirectory {

    /** The bind of the hash the caller read. */
    private static final String EXPECTED = "expected";

    /** The longest a deletion waits for the lock all deletions share unless told otherwise. */
    private static final Duration DEFAULT_LOCK_TIMEOUT = Duration.ofSeconds(10);

    /** Runs the statements. */
    private final DatabaseClient client;

    /** Groups the account row and its roles. */
    private final TransactionalOperator transactions;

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
    public R2dbcAccountDirectory(
        final DatabaseClient client, final TransactionalOperator transactions, final Clock clock) {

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
    public R2dbcAccountDirectory(
        final DatabaseClient client, final TransactionalOperator transactions, final Clock clock,
        final Duration lockTimeout) {

        this.client = Objects.requireNonNull(client, "client");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lockTimeout = Objects.requireNonNull(lockTimeout, "lockTimeout");

        if (lockTimeout.isZero() || lockTimeout.isNegative()) {

            throw new IllegalArgumentException("the lock timeout must be positive but was " + lockTimeout);
        }
    }

    @Override
    public Flow.Publisher<Account> findById(final UUID id) {

        return ReactorFlow.toFlow(find(AccountSql.ACCOUNT_BY_ID, AccountSql.ID, id));
    }

    @Override
    public Flow.Publisher<Account> findByUsername(final String username) {

        return ReactorFlow.toFlow(find(AccountSql.ACCOUNT_BY_USERNAME, AccountSql.USERNAME, username));
    }

    @Override
    public Flow.Publisher<Account> findByEmail(final String email) {

        return ReactorFlow.toFlow(find(AccountSql.ACCOUNT_BY_EMAIL, AccountSql.EMAIL, email));
    }

    @Override
    public Flow.Publisher<Account> create(final NewAccount account) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            final UUID id = UUID.randomUUID();
            final Instant now = clock.instant();
            final Account created = new Account(id, account.username(), account.email(), account.status(),
                account.passwordHash(), account.roles(), account.emailVerifiedAt());

            return transactions.transactional(R2dbcAccountInsert.of(client, id, account, now))
                .onErrorMap(DataIntegrityViolationException.class, AccountConflictException::new)
                .thenReturn(created);
        }));
    }

    @Override
    public Flow.Publisher<Boolean> replacePasswordHash(
        final UUID id, final @Nullable String expected, final String replacement) {

        DatabaseClient.GenericExecuteSpec spec
            = client.sql(AccountSql.REPLACE_HASH).bind("replacement", replacement).bind(AccountSql.ID, id);

        if (expected == null) {

            spec = spec.bindNull(EXPECTED, String.class);
        } else {

            spec = spec.bind(EXPECTED, expected);
        }
        return ReactorFlow.toFlow(spec.fetch().rowsUpdated().map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Long> count() {

        return ReactorFlow.toFlow(client.sql(AccountSql.COUNT_ACCOUNTS)
            .map(row -> row.get(0, Long.class))
            .one()
            .map(Objects::requireNonNull));
    }

    @Override
    public Flow.Publisher<Long> countActiveWithRole(final String role, final UUID excluding) {

        return ReactorFlow.toFlow(client.sql(AccountSql.COUNT_OTHER_ACTIVE_WITH_ROLE)
            .bind(AccountSql.ROLE, role)
            .bind(AccountSql.ID, excluding)
            .map(row -> row.get(0, Long.class))
            .one()
            .map(Objects::requireNonNull));
    }

    @Override
    public Flow.Publisher<Void> changeUsername(final UUID id, final String username) {

        return ReactorFlow.toFlow(client.sql(AccountSql.UPDATE_USERNAME)
            .bind(AccountSql.USERNAME, username)
            .bind(AccountSql.ID, id)
            .then()
            .onErrorMap(DataIntegrityViolationException.class, clash -> new AccountConflictException(clash)));
    }

    @Override
    public Flow.Publisher<Void> changeEmail(final UUID id, final String email, final Instant verifiedAt) {

        return ReactorFlow.toFlow(client.sql(AccountSql.UPDATE_EMAIL)
            .bind(AccountSql.EMAIL, email)
            .bind(AccountSql.VERIFIED, AccountSql.toDatabase(verifiedAt))
            .bind(AccountSql.ID, id)
            .then()
            .onErrorMap(DataIntegrityViolationException.class, clash -> new AccountConflictException(clash)));
    }

    @Override
    public Flow.Publisher<Boolean> verifyEmail(final UUID id, final String email, final Instant verifiedAt) {

        return ReactorFlow.toFlow(client.sql(AccountSql.VERIFY_EMAIL)
            .bind(AccountSql.VERIFIED, AccountSql.toDatabase(verifiedAt))
            .bind(AccountSql.ID, id)
            .bind(AccountSql.EMAIL, email)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Boolean> overwritePasswordHash(final UUID id, final String hash) {

        return ReactorFlow.toFlow(client.sql(AccountSql.OVERWRITE_HASH)
            .bind(AccountSql.HASH, hash)
            .bind(AccountSql.ID, id)
            .fetch()
            .rowsUpdated()
            .map(updated -> updated > 0));
    }

    @Override
    public Flow.Publisher<Boolean> delete(final UUID id) {

        return ReactorFlow.toFlow(client.sql(AccountSql.DELETE_ACCOUNT)
            .bind(AccountSql.ID, id)
            .fetch()
            .rowsUpdated()
            .map(deleted -> deleted > 0));
    }

    @Override
    public Flow.Publisher<Account> lockForDeletion(final UUID id) {

        return ReactorFlow
            .toFlow(R2dbcDeletionLock.holding(client, lockTimeout, find(AccountSql.LOCK_ACCOUNT, AccountSql.ID, id)));
    }

    private Mono<Account> find(final String sql, final String bind, final Object value) {

        return client.sql(sql)
            .bind(bind, value)
            .map(R2dbcAccountDirectory::row)
            .one()
            .flatMap(row -> client.sql(AccountSql.ROLES_OF)
                .bind(AccountSql.ID, row.id())
                .map(role -> role.get(AccountSql.ROLE, String.class))
                .all()
                .collect(HashSet<String>::new, Set::add)
                .map(row::withRoles));
    }

    private static AccountRow row(final Readable row) {

        return new AccountRow(Objects.requireNonNull(row.get(AccountSql.ID, UUID.class)),
            Objects.requireNonNull(row.get(AccountSql.USERNAME, String.class)), row.get(AccountSql.EMAIL, String.class),
            AccountStatus.valueOf(row.get(AccountSql.STATUS, String.class)),
            row.get(AccountSql.PASSWORD_HASH, String.class),
            AccountRow.instant(row.get(AccountSql.VERIFIED_AT, OffsetDateTime.class)));
    }
}
