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

package dev.daymor.ultimanexus.jvm.application.contract.statemachine;

/**
 * Outbound port the generated guarded-transition code calls to persist a
 * lifecycle-transition audit entry when an entity declares
 * {@code @StateMachine(history = true)}.
 *
 * <p>
 * This is the single seam between the framework's transition-history weave
 * and the concrete audit store. The framework ships a relational
 * implementation that appends to a per-entity history table; an application
 * may supply its own bean (an append-only log, an external audit service) by
 * declaring a {@code TransitionHistoryPort} of its own, which the
 * auto-configuration backs off in favour of. The {@code record} call is made
 * from inside the transition's write transaction, so a history row commits
 * atomically with the state change or not at all.
 * </p>
 *
 * {@snippet :
 *
 * TransitionHistoryPort historyPort = ...;
 *
 * historyPort.record(new TransitionRecord(orderId, "DRAFT", "SUBMITTED", "submit", Instant.now(), principal));
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionRecord
 * @since  0.9.0
 */
@FunctionalInterface
public interface TransitionHistoryPort {

    /**
     * Persists one lifecycle-transition audit entry.
     *
     * @param record the transition to record, never {@code null}.
     */
    void record(TransitionRecord record);
}
