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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** A blocking listener runs its check on the requesting thread, once, and only when asked. */
class AccountDeletionListenersTest {

    /** The code of the refusal. */
    private static final String CODE = "last_administrator";

    /** The journal entry of the guard. */
    private static final String GUARD = "guard";

    /** The journal entry of the cleanup. */
    private static final String CLEANUP = "cleanup";

    private static Account account() {

        return new Account(UUID.randomUUID(), "malcolm", null, AccountStatus.ACTIVE, null, Set.of("ADMIN"), null);
    }

    @Test
    void shouldRunNothingUntilTheSubscriberAsks() {

        final List<String> journal = new ArrayList<>();
        final AccountDeletionListener listener = AccountDeletionListeners.blocking(shown -> journal.add(GUARD));
        final RecordingSubscriber lazy = new RecordingSubscriber(false);

        listener.beforeDelete(account()).subscribe(lazy);

        assertThat(journal).isEmpty();
        assertThat(lazy.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE);
    }

    @Test
    void shouldRunTheGuardOnTheRequestingThreadAndComplete() {

        final List<Thread> threads = new ArrayList<>();
        final AccountDeletionListener listener
            = AccountDeletionListeners.blocking(shown -> threads.add(Thread.currentThread()));
        final RecordingSubscriber subscriber = new RecordingSubscriber(true);

        listener.beforeDelete(account()).subscribe(subscriber);

        assertThat(threads).containsExactly(Thread.currentThread());
        assertThat(subscriber.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE, RecordingSubscriber.COMPLETE);
    }

    @Test
    void shouldRefuseWithWhatTheGuardThrows() {

        final AccountDeletionRefusedException refusal = new AccountDeletionRefusedException(CODE, "Keep one.");
        final AccountDeletionListener listener = AccountDeletionListeners.blocking(shown -> {

            throw refusal;
        });
        final RecordingSubscriber subscriber = new RecordingSubscriber(true);

        listener.beforeDelete(account()).subscribe(subscriber);

        assertThat(subscriber.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE, RecordingSubscriber.ERROR);
        assertThat(subscriber.failure()).isSameAs(refusal);
    }

    @Test
    void shouldLeavePhasesAloneThatTheListenerDoesNotUse() {

        final List<String> journal = new ArrayList<>();
        final AccountDeletionListener listener = AccountDeletionListeners.blocking(shown -> journal.add(GUARD));
        final RecordingSubscriber subscriber = new RecordingSubscriber(true);

        listener.afterDelete(account()).subscribe(subscriber);

        assertThat(journal).isEmpty();
        assertThat(subscriber.signals()).containsExactly(RecordingSubscriber.SUBSCRIBE, RecordingSubscriber.COMPLETE);
    }

    @Test
    void shouldRunTheCleanupAfterTheDeletion() {

        final List<String> journal = new ArrayList<>();
        final AccountDeletionListener listener
            = AccountDeletionListeners.blocking(shown -> journal.add(GUARD), shown -> journal.add(CLEANUP));

        listener.beforeDelete(account()).subscribe(new RecordingSubscriber(true));
        listener.afterDelete(account()).subscribe(new RecordingSubscriber(true));

        assertThat(journal).containsExactly(GUARD, CLEANUP);
    }
}
