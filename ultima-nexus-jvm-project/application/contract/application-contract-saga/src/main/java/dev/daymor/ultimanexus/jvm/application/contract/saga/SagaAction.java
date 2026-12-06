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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

/**
 * One unit of work in a saga — either a forward action or the
 * compensation that undoes it.
 *
 * <p>
 * Both directions have the same shape: read what earlier steps published,
 * do the work, and publish whatever the rest of the saga needs. Modelling
 * them with one type is what lets the coordinator run a saga backwards as
 * naturally as forwards.
 * </p>
 *
 * <p>
 * An action signals failure by throwing. The coordinator catches it,
 * stops going forward, and compensates what committed — so there is no
 * separate failure-return convention to remember.
 * </p>
 *
 * {@snippet :
 *
 * SagaAction reserve = context -> {
 *
 *     String reservationId = inventory.reserve(context.require("sku", String.class));
 *     return context.with("reservationId", reservationId);
 * };
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaStep
 * @since  0.9.0
 */
@FunctionalInterface
public interface SagaAction {

    /**
     * Performs the work and returns the context the next step sees.
     *
     * @param  context   what every preceding step published, never
     *                   {@code null}.
     * @return           the context to carry forward, never {@code null};
     *                   return the argument unchanged when the step
     *                   publishes nothing.
     * @throws Exception when the work fails, which asks the coordinator
     *                   to compensate.
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings(
        value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "A saga step wraps arbitrary business work, whose checked failure must reach the "
            + "coordinator unchanged so the compensation decision is made on the original cause.")
    SagaContext execute(SagaContext context) throws Exception;
}
