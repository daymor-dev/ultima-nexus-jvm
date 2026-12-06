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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionListener;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A deletion listener that records what it was asked, whether the transaction was open, and can refuse or fail. */
final class RecordingListener implements AccountDeletionListener {

    /** The transaction the deletion runs in. */
    private final RecordedTransaction transaction;

    /** The name that tells this listener's entries from another's. */
    private final String name;

    /** What every listener appends to, in order. */
    private final List<String> journal;

    /** The refusal the guard fails with, if any. */
    private final AtomicReference<RuntimeException> refusal = new AtomicReference<>();

    /** The failure the after hook fails with, if any. */
    private final AtomicReference<RuntimeException> afterFailure = new AtomicReference<>();

    /** The accounts the guard was shown. */
    private final List<Account> seen = Collections.synchronizedList(new ArrayList<>());

    RecordingListener(final RecordedTransaction transaction, final String name, final List<String> journal) {

        this.transaction = transaction;
        this.name = name;
        this.journal = journal;
    }

    void refuseWith(final RuntimeException failure) {

        refusal.set(failure);
    }

    void failAfterWith(final RuntimeException failure) {

        afterFailure.set(failure);
    }

    List<Account> shown() {

        return List.copyOf(seen);
    }

    @Override
    public Flow.Publisher<Void> beforeDelete(final Account account) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            seen.add(account);
            journal.add(transaction.stamp(name + ":before"));

            if (refusal.get() != null) {

                return Mono.error(refusal.get());
            }
            return Mono.empty();
        }));
    }

    @Override
    public Flow.Publisher<Void> afterDelete(final Account account) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            journal.add(transaction.stamp(name + ":after"));

            if (afterFailure.get() != null) {

                return Mono.error(afterFailure.get());
            }
            return Mono.empty();
        }));
    }
}
