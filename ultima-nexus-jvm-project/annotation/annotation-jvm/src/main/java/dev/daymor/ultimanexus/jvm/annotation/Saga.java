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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Turns a type into an orchestrated saga — a business transaction whose
 * steps span services and which undoes itself by compensation rather
 * than by rollback.
 *
 * <p>
 * A transaction that reaches beyond one database has no rollback: once a
 * step has charged a card or reserved stock in another service, the only
 * way back is a business action that reverses it. The framework generates
 * a coordinator that runs the {@link SagaStep} methods in order, records
 * each outcome durably, and on failure invokes the compensations of the
 * committed steps in reverse.
 * </p>
 *
 * <p>
 * The generated coordinator is orchestrated rather than choreographed —
 * one component drives the sequence, instead of each service reacting to
 * the last one's event. Orchestration keeps the whole transaction
 * inspectable in one place, which is what makes a stuck saga diagnosable;
 * a choreographed equivalent remains available by composing
 * {@link Events} with messaging, and is the better fit when no service
 * should know the others exist.
 * </p>
 *
 * <p>
 * Because progress is written to a durable log before each step, a saga
 * interrupted by a restart is resumed rather than abandoned half-applied.
 * The in-memory log is the default, which is honest for a single instance
 * and for tests; a persistent log makes recovery real without changing a
 * step.
 * </p>
 *
 * {@snippet :
 * @Saga
 * public class PlaceOrder {
 *
 *     @SagaStep(compensate = "releaseStock")
 *     public String reserveStock(String sku) {
 *
 *         return inventory.reserve(sku);
 *     }
 *
 *     public void releaseStock(String reservationId) {
 *
 *         inventory.release(reservationId);
 *     }
 *
 *     @SagaStep(kind = SagaStepKind.PIVOT)
 *     public String capturePayment(String orderId) {
 *
 *         return payments.capture(orderId);
 *     }
 *
 *     @SagaStep(kind = SagaStepKind.RETRIABLE)
 *     public void scheduleShipping(String orderId) {
 *
 *         shipping.schedule(orderId);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStep
 * @see    SagaStepKind
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Saga {

    /**
     * The saga's stable name, as it appears in the durable log and on
     * the saga-status page.
     *
     * <p>
     * When empty (the default), the name is the kebab-case of the
     * annotated type's simple name (for example
     * {@code PlaceOrder -> place-order}). Set it explicitly to keep the
     * log identity stable across a rename, so an in-flight saga can
     * still be resumed.
     * </p>
     *
     * @return the saga name, or empty for kebab-case derivation.
     */
    String value() default "";

    /**
     * Whether the generated coordinator runs the saga reactively.
     *
     * <p>
     * A saga spends most of its life waiting on other services, which is
     * exactly the work a reactive stack does without holding a thread
     * per transaction. Set {@code true} on the reactive stack so every
     * step and compensation composes inside the reactive chain rather
     * than blocking an event loop.
     * </p>
     *
     * @return {@code true} to generate the reactive coordinator.
     */
    boolean reactive() default false;
}
