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

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Refuses to delete the last administrator, counting the others from a connection of its own, and waits for the
 * other deletion's guard so that, without the lock that serializes deletions, both would count the other.
 */
final class LastAdministratorGuard implements AccountDeletionListener {

    /** The code the guard refuses under. */
    static final String CODE = "last_administrator";

    /** What the refused caller is told. */
    private static final String REFUSAL = "The last administrator cannot be deleted.";

    /** Counts the administrators other than the account, seen from a connection of its own. */
    private static final String OTHER_ADMINS
        = "SELECT count(*) FROM local_account_role WHERE role = 'ADMIN' AND account_id <> ?";

    /** How long the guards of two deletions wait for each other. */
    private static final long MEETING_SECONDS = 2;

    /** Lets the two guards count before either deletion goes on. */
    private final CountDownLatch meeting = new CountDownLatch(2);

    @Override
    public Flow.Publisher<Void> beforeDelete(final Account account) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> {

            final Integer others = StoreDatabase.template().queryForObject(OTHER_ADMINS, Integer.class, account.id());
            meeting.countDown();

            try {

                meeting.await(MEETING_SECONDS, TimeUnit.SECONDS);
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
            }

            if (others != null && others == 0) {

                throw new AccountDeletionRefusedException(CODE, REFUSAL);
            }
        }));
    }
}
