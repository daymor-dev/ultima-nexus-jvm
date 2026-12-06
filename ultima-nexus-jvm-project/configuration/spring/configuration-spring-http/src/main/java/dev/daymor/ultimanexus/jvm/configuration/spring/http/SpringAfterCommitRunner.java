/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.http;

import java.util.Objects;

import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import dev.daymor.ultimanexus.jvm.application.contract.http.AfterCommitRunner;

/**
 * {@link AfterCommitRunner} that defers a task to after the current
 * transaction commits using Spring's {@link TransactionSynchronizationManager}.
 *
 * <p>
 * When a transaction synchronization is active, the task is registered to run
 * in {@link TransactionSynchronization#afterCommit()} — so a store-keeping HTTP
 * call runs only once the persisted write has committed, never holding the
 * database transaction open across the network round trip. When no transaction
 * is active the task runs immediately, so the seam behaves correctly outside a
 * transactional context (a plain call, a test without a transaction).
 * </p>
 *
 * {@snippet :
 *
 * AfterCommitRunner runner = new SpringAfterCommitRunner();
 *
 * runner.run(() -> httpClientPort.send(request, Shipment.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    AfterCommitRunner
 * @since  0.9.0
 */
public final class SpringAfterCommitRunner implements AfterCommitRunner {

    @Override
    public void run(final Runnable task) {

        Objects.requireNonNull(task, "task");

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {

                @Override
                public void afterCommit() {

                    task.run();
                }
            });
        } else {

            task.run();
        }
    }
}
