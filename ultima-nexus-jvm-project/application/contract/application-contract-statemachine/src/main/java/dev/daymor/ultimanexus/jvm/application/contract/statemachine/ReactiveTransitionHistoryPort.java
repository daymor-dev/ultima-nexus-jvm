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

import java.util.concurrent.Flow;

/**
 * Reactive peer of {@link TransitionHistoryPort}: the outbound port the generated
 * reactive guarded-transition code calls to persist a lifecycle-transition audit
 * entry when an entity declares {@code @StateMachine(history = true)}.
 *
 * <p>
 * The returned publisher is composed into the transition's own pipeline, so an
 * implementation that writes through the same reactive connection (the framework's
 * R2DBC implementation does) writes the row in the transition's transaction: a
 * rolled-back transition leaves no history row. The publisher completes empty once
 * the entry is stored. An application may supply its own bean to redirect the audit
 * trail, which the auto-configuration backs off in favour of.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveTransitionHistoryPort historyPort = ...;
 *
 * Flow.Publisher<Void> written = historyPort
 *     .record(new TransitionRecord("Order", orderId, "DRAFT", "SUBMITTED", "submit", Instant.now(), principal));
 * }
 *
 * @author Malcolm Rozé
 * @see    TransitionHistoryPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveTransitionHistoryPort {

    /**
     * Persists one lifecycle-transition audit entry.
     *
     * @param  record the transition to record, never {@code null}.
     * @return        a publisher that completes empty once the entry is stored.
     */
    Flow.Publisher<Void> record(TransitionRecord record);
}
