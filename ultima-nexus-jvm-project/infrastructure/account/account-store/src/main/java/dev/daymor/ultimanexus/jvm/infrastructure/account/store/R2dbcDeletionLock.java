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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import java.time.Duration;

import io.r2dbc.spi.R2dbcException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;

/**
 * Takes the lock that serializes account deletions, on the reactive stack.
 *
 * <p>
 * A transaction-scoped advisory lock that every deletion takes, so deletions run one after another and a guard sees
 * the committed result of the one before it; then the caller's read of the account row, which locks the row. Both
 * waits are bounded by {@code lock_timeout}, and a wait that runs out is an {@link AccountDeletionBusyException}. A
 * lock taken outside a transaction would be released at once, so that fails instead.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Account> locked = R2dbcDeletionLock.holding(client, Duration.ofSeconds(10), readTheRowForUpdate);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class R2dbcDeletionLock {

    private R2dbcDeletionLock() {

        // Not instantiable
    }

    /**
     * Takes the lock and reads under it.
     *
     * @param  <T>         what the read answers.
     * @param  client      runs the statements, in the subscriber's transaction.
     * @param  lockTimeout the longest a lock wait lasts, positive.
     * @param  read        reads while the lock is held.
     * @return             a publisher of what the read answers.
     */
    static <T> Mono<T> holding(final DatabaseClient client, final Duration lockTimeout, final Mono<T> read) {

        return TransactionSynchronizationManager.forCurrentTransaction()
            .onErrorMap(NoTransactionException.class,
                absent -> new IllegalStateException(AccountSql.OUTSIDE_TRANSACTION, absent))
            .filter(TransactionSynchronizationManager::isActualTransactionActive)
            .switchIfEmpty(Mono.error(() -> new IllegalStateException(AccountSql.OUTSIDE_TRANSACTION)))
            .then(client.sql(AccountSql.boundLockWaits(lockTimeout)).then())
            .then(client.sql(AccountSql.SERIALIZE_DELETIONS).then())
            .then(read)
            .onErrorMap(R2dbcDeletionLock::isLockTimeout, AccountDeletionBusyException::new);
    }

    private static boolean isLockTimeout(final Throwable failure) {

        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {

            if (cause instanceof final R2dbcException r2dbc
                && AccountSql.LOCK_NOT_AVAILABLE.equals(r2dbc.getSqlState())) {

                return true;
            }
        }
        return false;
    }
}
