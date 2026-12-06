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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** An erasure that records the accounts it was asked to erase. */
final class RecordedErasure implements AccountErasure {

    /** The transaction the deletion runs in. */
    private final RecordedTransaction transaction;

    /** What happened, in order, shared with the listeners. */
    private final List<String> journal;

    /** Whether the next erasure fails. */
    private final AtomicBoolean failing = new AtomicBoolean();

    /** The accounts erased, in order. */
    private final List<UUID> erased = new CopyOnWriteArrayList<>();

    RecordedErasure(final RecordedTransaction transaction, final List<String> journal) {

        this.transaction = transaction;
        this.journal = journal;
    }

    List<UUID> all() {

        return List.copyOf(erased);
    }

    void failFromNowOn() {

        failing.set(true);
    }

    @Override
    public Flow.Publisher<Void> erase(final UUID accountId) {

        if (failing.get()) {

            return ReactorFlow.toFlow(Mono.error(new IllegalStateException("the erasure failed")));
        }
        journal.add(transaction.stamp("erase"));
        erased.add(accountId);
        return AccountErasures.none().erase(accountId);
    }
}
