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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/** The blocking transaction runs the whole deletion inside the transaction it is given, on the calling thread. */
class AccountTransactionTest {

    /** The journal entry of the begin. */
    private static final String BEGIN = "begin";

    /** The journal entry of the work. */
    private static final String WORK = "work";

    /** The journal entry of the commit. */
    private static final String COMMIT = "commit";

    /** The journal entry of the rollback. */
    private static final String ROLLBACK = "rollback";

    private static AccountTransaction journaling(final List<String> journal) {

        return AccountTransaction.blocking(work -> {

            journal.add(BEGIN);

            try {

                work.run();
            } catch (final AccountDeletionRefusedException failure) {

                journal.add(ROLLBACK);
                throw failure;
            }
            journal.add(COMMIT);
        });
    }

    @Test
    void shouldRunTheWorkBetweenBeginAndCommitOnTheCallingThread() {

        final List<String> journal = new ArrayList<>();
        final Thread caller = Thread.currentThread();
        final Flow.Publisher<Void> work = ReactorFlow.toFlow(Mono.<Void>fromRunnable(() -> {

            journal.add(WORK);
            assertThat(Thread.currentThread()).isSameAs(caller);
        }));

        Publishers.await(journaling(journal).required(work));

        assertThat(journal).containsExactly(BEGIN, WORK, COMMIT);
    }

    @Test
    void shouldRollBackAndKeepTheTypeOfTheFailure() {

        final List<String> journal = new ArrayList<>();
        final Flow.Publisher<Void> work
            = ReactorFlow.toFlow(Mono.<Void>error(new AccountDeletionRefusedException("code", "no")));

        final Throwable failure = Publishers.failureOf(journaling(journal).required(work));

        assertThat(failure).isInstanceOf(AccountDeletionRefusedException.class);
        assertThat(journal).containsExactly(BEGIN, ROLLBACK);
    }

    @Test
    void shouldOpenNothingBeforeTheTransactionIsSubscribed() {

        final List<String> journal = new ArrayList<>();

        journaling(journal).required(ReactorFlow.toFlow(Mono.<Void>empty()));

        assertThat(journal).isEmpty();
    }

    @Test
    void shouldRunTheWorkAsItIsWhenUnmanaged() {

        final List<String> journal = new ArrayList<>();
        final Flow.Publisher<Void> work = ReactorFlow.toFlow(Mono.<Void>fromRunnable(() -> journal.add(WORK)));

        Publishers.await(AccountTransaction.unmanaged().required(work));

        assertThat(journal).containsExactly(WORK);
    }
}
