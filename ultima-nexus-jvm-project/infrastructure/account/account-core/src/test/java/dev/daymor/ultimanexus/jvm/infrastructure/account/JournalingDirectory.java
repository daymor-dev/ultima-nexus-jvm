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
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/** A directory that journals when an account was locked and when its row was removed, and whether in a transaction. */
final class JournalingDirectory extends DelegatingDirectory {

    /** The transaction the deletion runs in. */
    private final RecordedTransaction transaction;

    /** What happened, in order. */
    private final List<String> journal;

    JournalingDirectory(
        final AccountDirectory delegate, final RecordedTransaction transaction, final List<String> journal) {

        super(delegate);
        this.transaction = transaction;
        this.journal = journal;
    }

    @Override
    public Flow.Publisher<Account> lockForDeletion(final UUID id) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            journal.add(transaction.stamp("lock"));
            return ReactorFlow.toMono(super.lockForDeletion(id));
        }));
    }

    @Override
    public Flow.Publisher<Boolean> delete(final UUID id) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            journal.add(transaction.stamp("row"));
            return ReactorFlow.toMono(super.delete(id));
        }));
    }
}
