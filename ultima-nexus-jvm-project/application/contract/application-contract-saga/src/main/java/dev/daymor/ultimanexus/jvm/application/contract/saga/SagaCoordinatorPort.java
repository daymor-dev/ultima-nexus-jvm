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
 * Runs a saga forward and, when a step fails, unwinds it.
 *
 * <p>
 * The seam between a business transaction and whatever drives it. The
 * framework's own coordinator runs the steps in-process against a durable
 * log; an application that already runs a workflow engine implements this
 * port over that engine instead, and the steps do not change.
 * </p>
 *
 * <p>
 * The contract the implementation owes: run steps in declaration order;
 * on failure, invoke the compensation of every {@link
 * SagaStepKind#COMPENSATABLE} step that committed, in reverse order; stop
 * compensating at the pivot, because a saga past its point of no return
 * is driven forward instead; and record every transition durably before
 * moving on, so an interrupted saga can be resumed rather than lost.
 * </p>
 *
 * {@snippet :
 * SagaResult result = coordinator.run(placeOrder, SagaContext.of("orderId", orderId));
 *
 * if (!result.isSuccessful()) {
 *
 *     return Problem.conflict(result.record().failedStep().orElseThrow().failure());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaDefinition
 * @see    SagaResult
 * @see    SagaLogPort
 * @since  0.9.0
 */
public interface SagaCoordinatorPort {

    /**
     * Runs the saga to a terminal state and returns what happened.
     *
     * <p>
     * A business failure is reported through the returned result rather
     * than thrown, so the ordinary "the transaction did not happen" path
     * needs no catch block.
     * </p>
     *
     * @param  definition the saga to run, never {@code null}.
     * @param  context    the values the first step reads, never
     *                    {@code null}.
     * @return            the outcome, never {@code null}.
     */
    SagaResult run(SagaDefinition definition, SagaContext context);

    /**
     * Resumes a saga that was interrupted before reaching a terminal
     * state.
     *
     * <p>
     * Called after a restart for each saga the log still shows as
     * running. The steps already recorded as committed are not re-run;
     * the saga continues from where it stopped, forward or unwinding
     * according to what the log says was happening.
     * </p>
     *
     * @param  definition the saga's definition, never {@code null}.
     * @param  sagaId     the interrupted execution's id, never
     *                    {@code null}.
     * @return            the outcome, never {@code null}.
     */
    SagaResult resume(SagaDefinition definition, String sagaId);
}
