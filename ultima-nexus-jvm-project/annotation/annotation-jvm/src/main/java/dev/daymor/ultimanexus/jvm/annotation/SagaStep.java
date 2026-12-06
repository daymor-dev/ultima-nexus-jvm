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
 * One step of a {@link Saga} — a forward business method and, for a
 * compensatable step, the method that undoes it.
 *
 * <p>
 * Both methods are ordinary methods on the annotated type: the framework
 * supplies the ordering, the durable record, and the reverse-order unwind,
 * while the business meaning of doing and undoing stays code the author
 * writes and can test directly.
 * </p>
 *
 * <p>
 * The compensation is named rather than inferred because undoing is a
 * business decision, not a mechanical inverse — releasing a reservation,
 * refunding a charge, and cancelling a shipment look nothing alike, and
 * guessing one from the other would be guessing at the domain.
 * </p>
 *
 * {@snippet :
 *
 * @SagaStep(compensate = "releaseStock")
 * public String reserveStock(String sku) {
 *
 *     return inventory.reserve(sku);
 * }
 *
 * public void releaseStock(String reservationId) {
 *
 *     inventory.release(reservationId);
 * }
 *
 * // The point of no return: the money has moved, so nothing before it unwinds.
 * @SagaStep(kind = SagaStepKind.PIVOT)
 * public String capturePayment(String orderId) {
 *
 *     return payments.capture(orderId);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    Saga
 * @see    SagaStepKind
 * @since  0.9.0
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.CLASS)
public @interface SagaStep {

    /**
     * The name of the method undoing this step, required for a
     * {@link SagaStepKind#COMPENSATABLE} step and rejected for any other
     * kind.
     *
     * <p>
     * The named method must exist on the same type. A compensation that
     * cannot be resolved is refused at compile time rather than
     * discovered mid-unwind, when the transaction has already committed
     * work that can no longer be undone.
     * </p>
     *
     * @return the compensating method's name, or empty for a pivot or
     *         retriable step.
     */
    String compensate() default "";

    /**
     * How this step behaves when a later step fails.
     *
     * @return the step's kind, {@link SagaStepKind#COMPENSATABLE} by
     *         default.
     */
    SagaStepKind kind() default SagaStepKind.COMPENSATABLE;

    /**
     * The step's stable name, as it appears in the durable log and on
     * the saga-status page.
     *
     * <p>
     * When empty (the default), the name is the kebab-case of the method
     * name (for example {@code reserveStock -> reserve-stock}). Set it
     * explicitly to keep a step's log identity stable across a method
     * rename, so an in-flight saga can still be resumed.
     * </p>
     *
     * @return the step name, or empty for kebab-case derivation.
     */
    String name() default "";

    /**
     * The position of this step in the saga, lowest first.
     *
     * <p>
     * When left at the default, steps run in the order the annotated
     * methods are declared. An explicit order is worth setting when the
     * sequence matters more than the reading order of the file.
     * </p>
     *
     * @return the step's position, or {@link Integer#MAX_VALUE} to keep
     *         declaration order.
     */
    int order() default Integer.MAX_VALUE;
}
