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

package dev.daymor.ultimanexus.jvm.application.contract.http;

/**
 * Runs a task after the current write transaction commits, so a store-keeping
 * HTTP call never blocks or rolls back the persisted write.
 *
 * <p>
 * A store-keeping output adapter persists the entity and then forwards the
 * persisted state to a downstream service. Issuing that network call
 * <em>inside</em> the write transaction would hold the database transaction
 * open across the round trip and still leave the dual-write problem (the row
 * may commit while the call fails). This port defers the call to after the
 * commit: the row is durably persisted first, then the side-effect runs off the
 * transaction. When no transaction is active the task runs immediately, so the
 * seam behaves correctly outside a transactional context too.
 * </p>
 *
 * <p>
 * The default implementation registers an after-commit transaction
 * synchronization; an alternative backend (an outbox relay, a retrying
 * dispatcher) implements the same port without touching generated code, exactly
 * as {@link HttpClientPort} decouples the adapter from its HTTP backend.
 * </p>
 *
 * {@snippet :
 * AfterCommitRunner afterCommitRunner = ...;
 *
 * afterCommitRunner.run(() -> httpClientPort.send(request, Shipment.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface AfterCommitRunner {

    /**
     * Runs the task after the current transaction commits, or immediately when
     * no transaction is active.
     *
     * @param task the task to run, never {@code null}.
     */
    void run(Runnable task);
}
