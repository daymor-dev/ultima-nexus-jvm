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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Consumer;

/**
 * Builds deletion listeners for an application that is blocking, so it need not write a publisher.
 *
 * <p>
 * The check runs on the thread that subscribes, which is the thread the deletion's transaction is bound to on the
 * servlet stack, so a query made by the check sees the locked account and the committed result of every deletion
 * before it. A reactive application returns its own publisher from {@link AccountDeletionListener#beforeDelete}.
 * </p>
 *
 * {@snippet :
 *
 * AccountDeletionListener guard = AccountDeletionListeners.blocking(account -> {
 *
 *     if (admins.otherThan(account) == 0) {
 *
 *         throw new AccountDeletionRefusedException("last_administrator", "The last administrator cannot be deleted.");
 *     }
 * });
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountDeletionListeners {

    /** The name of the guard argument. */
    private static final String GUARD = "guard";

    private AccountDeletionListeners() {

        // Not instantiable
    }

    /**
     * A guard that runs blocking code before the deletion.
     *
     * @param  guard checks the account and throws {@link AccountDeletionRefusedException} to refuse.
     * @return       the listener.
     */
    public static AccountDeletionListener blocking(final Consumer<Account> guard) {

        Objects.requireNonNull(guard, GUARD);

        return new AccountDeletionListener() {

            @Override
            public Flow.Publisher<Void> beforeDelete(final Account account) {

                return new DeferredPublisher(() -> guard.accept(account));
            }
        };
    }

    /**
     * A listener that runs blocking code before the deletion and again after the account row is gone.
     *
     * @param  guard   checks the account and throws {@link AccountDeletionRefusedException} to refuse.
     * @param  cleanup finishes the application's work for the account that was deleted; a failure rolls the
     *                 deletion back.
     * @return         the listener.
     */
    public static AccountDeletionListener blocking(final Consumer<Account> guard, final Consumer<Account> cleanup) {

        Objects.requireNonNull(guard, GUARD);
        Objects.requireNonNull(cleanup, "cleanup");

        return new AccountDeletionListener() {

            @Override
            public Flow.Publisher<Void> beforeDelete(final Account account) {

                return new DeferredPublisher(() -> guard.accept(account));
            }

            @Override
            public Flow.Publisher<Void> afterDelete(final Account account) {

                return new DeferredPublisher(() -> cleanup.accept(account));
            }
        };
    }
}
