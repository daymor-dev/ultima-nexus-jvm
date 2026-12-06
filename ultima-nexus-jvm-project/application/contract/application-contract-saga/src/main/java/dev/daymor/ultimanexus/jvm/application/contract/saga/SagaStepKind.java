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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

/**
 * How a step behaves when something later in the saga fails.
 *
 * <p>
 * A saga is not uniformly reversible. Steps before the point of no
 * return can be undone, the step that crosses it cannot, and steps after
 * it must be driven to completion because there is no longer anything to
 * fall back to. Treating every step as equally compensatable is the
 * usual way a saga leaves a transaction half-applied, so the distinction
 * is explicit here rather than left to the author's discretion.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SagaStep
 * @since  0.9.0
 */
public enum SagaStepKind {

    /**
     * The step can be undone, and will be if a later step fails.
     *
     * <p>
     * The default, and the only kind whose compensation is ever
     * invoked. Reserving stock or placing a hold on funds belongs here:
     * both have a business action that reverses them.
     * </p>
     */
    COMPENSATABLE,

    /**
     * The step crosses the point of no return.
     *
     * <p>
     * Once it commits, the saga is committed: the steps before it are
     * never compensated, and the steps after it are retried until they
     * succeed. Capturing a payment is the canonical example — the money
     * has moved, and the rest of the transaction has to catch up rather
     * than unwind. A saga has at most one pivot; if it fails, everything
     * before it compensates as usual, because the crossing did not
     * happen.
     * </p>
     */
    PIVOT,

    /**
     * The step runs after the point of no return and must eventually
     * succeed.
     *
     * <p>
     * It is retried rather than compensated, because there is nothing
     * left to unwind — the pivot already committed. Scheduling a
     * delivery for an order whose payment was captured belongs here: the
     * only acceptable outcome is that it eventually happens.
     * </p>
     */
    RETRIABLE
}
