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

import java.util.concurrent.Flow;

/**
 * Reactive peer of {@link SagaCoordinatorPort}, running a saga without
 * blocking the calling thread.
 *
 * <p>
 * A saga is mostly waiting on other services, which is precisely the work
 * a reactive stack exists to do without holding a thread per transaction.
 * Returning a publisher keeps the whole saga — every step and every
 * compensation — inside the reactive chain.
 * </p>
 *
 * <p>
 * The publisher completes with a {@link SagaResult} in both outcomes: a
 * saga that failed and compensated emits its result normally rather than
 * signalling {@code onError}, because "the transaction did not happen" is
 * a business answer, not a stream failure. {@code onError} is reserved
 * for a coordinator that could not run at all.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<SagaResult> result = coordinator.run(placeOrder, SagaContext.of("orderId", orderId));
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaCoordinatorPort
 * @see    ReactiveSagaDefinition
 * @since  0.9.0
 */
public interface ReactiveSagaCoordinatorPort {

    /**
     * Runs the saga to a terminal state, emitting what happened.
     *
     * @param  definition the saga to run, never {@code null}.
     * @param  context    the values the first step reads, never
     *                    {@code null}.
     * @return            a publisher emitting exactly one result, never
     *                    {@code null}.
     */
    Flow.Publisher<SagaResult> run(ReactiveSagaDefinition definition, SagaContext context);

    /**
     * Resumes a saga that was interrupted before reaching a terminal
     * state.
     *
     * <p>
     * The steps the log records as committed are not re-run; the saga
     * continues from where it stopped.
     * </p>
     *
     * @param  definition the saga's definition, never {@code null}.
     * @param  sagaId     the interrupted execution's id, never
     *                    {@code null}.
     * @return            a publisher emitting exactly one result, never
     *                    {@code null}.
     */
    Flow.Publisher<SagaResult> resume(ReactiveSagaDefinition definition, String sagaId);
}
