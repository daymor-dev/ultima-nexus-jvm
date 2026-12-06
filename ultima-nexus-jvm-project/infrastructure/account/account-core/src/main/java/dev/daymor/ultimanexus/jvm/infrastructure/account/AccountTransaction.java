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

import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Consumer;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Runs an account's deletion as one unit of work: all of it commits, or none of it does.
 *
 * <p>
 * The deletion locks the account, asks the application's guards, erases, revokes the sessions and removes the row
 * inside it, so a refusal or a failure part-way leaves the account and its sessions exactly as they were. The
 * servlet stack runs it in a blocking transaction on the calling thread ({@link #blocking}), the reactive stack in
 * the subscriber's reactive transaction (the starter wraps a {@code TransactionalOperator}). The stores need the
 * transaction to hold their locks: {@link #unmanaged()} is for stores that keep no locks, such as the in-memory ones
 * of a test.
 * </p>
 *
 * {@snippet :
 *
 * AccountTransaction transaction
 *     = AccountTransaction.blocking(work -> transactions.executeWithoutResult(status -> work.run()));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface AccountTransaction {

    /**
     * Runs the work inside a transaction.
     *
     * @param  work the work, which is cold: nothing runs before the transaction is open.
     * @return      a publisher completing after the transaction committed, or failing with what the work failed with
     *              after it rolled back.
     */
    Flow.Publisher<Void> required(Flow.Publisher<Void> work);

    /**
     * A transaction of the servlet stack: the work is awaited on the calling thread inside the transaction the
     * function opens, never longer than the call timeout.
     *
     * @param  transaction runs the work it is given inside a transaction on the calling thread, and lets what the work
     *                     throws reach the caller after rolling back.
     * @return             the transaction.
     */
    static AccountTransaction blocking(final Consumer<Runnable> transaction) {

        Objects.requireNonNull(transaction, "transaction");

        return work -> ReactorFlow.toFlow(Mono.fromRunnable(
            () -> transaction.accept(() -> CallBlocking.await("the account deletion", ReactorFlow.toMono(work)))));
    }

    /**
     * No transaction, for stores that keep no locks, such as the in-memory ones of a test. A real database needs
     * {@link #blocking} or the reactive transaction, or the deletion cannot be serialized or rolled back.
     *
     * @return the work, run as it is.
     */
    static AccountTransaction unmanaged() {

        return work -> work;
    }
}
