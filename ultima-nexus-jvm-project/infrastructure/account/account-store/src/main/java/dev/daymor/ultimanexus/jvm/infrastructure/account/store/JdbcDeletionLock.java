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

import java.sql.SQLException;
import java.time.Duration;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;

/**
 * Takes the lock that serializes account deletions, on the blocking stack.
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
 * Account locked = JdbcDeletionLock.holding(client, Duration.ofSeconds(10), () -> readTheRowForUpdate());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JdbcDeletionLock {

    private JdbcDeletionLock() {

        // Not instantiable
    }

    /**
     * Takes the lock and reads under it.
     *
     * @param  <T>         what the read answers.
     * @param  client      runs the statements, in the caller's transaction.
     * @param  lockTimeout the longest a lock wait lasts, positive.
     * @param  read        reads while the lock is held.
     * @return             what the read answered.
     */
    static <
        T> @Nullable T holding(final JdbcClient client, final Duration lockTimeout, final Supplier<@Nullable T> read) {

        if (!TransactionSynchronizationManager.isActualTransactionActive()) {

            throw new IllegalStateException(AccountSql.OUTSIDE_TRANSACTION);
        }

        try {

            client.sql(AccountSql.boundLockWaits(lockTimeout)).update();
            client.sql(AccountSql.SERIALIZE_DELETIONS).query().listOfRows();
            return read.get();
        } catch (final DataAccessException failure) {

            if (isLockTimeout(failure)) {

                throw new AccountDeletionBusyException(failure);
            }
            throw failure;
        }
    }

    private static boolean isLockTimeout(final Throwable failure) {

        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {

            if (cause instanceof final SQLException sql && AccountSql.LOCK_NOT_AVAILABLE.equals(sql.getSQLState())) {

                return true;
            }
        }
        return false;
    }
}
