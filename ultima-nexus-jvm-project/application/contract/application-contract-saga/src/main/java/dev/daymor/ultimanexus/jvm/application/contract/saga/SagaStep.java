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

import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * One step of a saga: the forward action, how it behaves on failure, and
 * the compensation that undoes it.
 *
 * <p>
 * Pairing the action with its compensation in one value is deliberate.
 * The two are meaningless apart — a compensation exists only to undo its
 * own action — and keeping them together means the coordinator can never
 * run one without knowing the other, which is how half-applied
 * transactions happen.
 * </p>
 *
 * <p>
 * A {@link SagaStepKind#COMPENSATABLE} step without a compensation is
 * rejected at construction rather than at the moment of failure: a saga
 * that discovers mid-unwind that it cannot undo a step has already lost.
 * {@link SagaStepKind#PIVOT} and {@link SagaStepKind#RETRIABLE} steps
 * take no compensation, because neither is ever compensated.
 * </p>
 *
 * {@snippet :
 *
 * SagaStep reserve = SagaStep.compensatable("reserve-stock",
 *     context -> context.with("reservationId", inventory.reserve(sku)), context -> {
 *
 *         inventory.release(context.require("reservationId", String.class));
 *         return context;
 *     });
 *
 * SagaStep capture = SagaStep.pivot("capture-payment", context -> context.with("receiptId", payments.capture(amount)));
 * }
 *
 * @param  name         the step's stable name, used in the durable log
 *                      and in diagnostics.
 * @param  kind         how the step behaves when a later step fails.
 * @param  action       the forward work.
 * @param  compensation the work undoing the action, or {@code null} for a
 *                      pivot or retriable step.
 * @author              Malcolm Rozé
 * @see                 SagaStepKind
 * @see                 SagaCoordinatorPort
 * @since               0.9.0
 */
public record SagaStep(String name, SagaStepKind kind, SagaAction action, @Nullable SagaAction compensation) {

    /**
     * Creates a step, rejecting a compensatable one that cannot be
     * undone.
     *
     * @param name         the step's stable name, never {@code null} or
     *                     blank.
     * @param kind         how the step behaves on failure, never
     *                     {@code null}.
     * @param action       the forward work, never {@code null}.
     * @param compensation the undo work, required for a compensatable
     *                     step and rejected for any other kind.
     */
    public SagaStep {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(action, "action");

        if (name.isBlank()) {

            throw new IllegalArgumentException("A saga step needs a non-blank name to appear in the log");
        }

        if (kind == SagaStepKind.COMPENSATABLE && compensation == null) {

            throw new IllegalArgumentException("Compensatable step '"
                + name
                + "' declares no compensation, so a later failure could not undo it; "
                + "give it one, or declare it as a pivot or retriable step");
        }

        if (kind != SagaStepKind.COMPENSATABLE && compensation != null) {

            throw new IllegalArgumentException("Step '"
                + name
                + "' is "
                + kind
                + ", which is never compensated, yet declares a compensation that would never run");
        }
    }

    /**
     * Creates a compensatable step.
     *
     * @param  name         the step's stable name, never {@code null}.
     * @param  action       the forward work, never {@code null}.
     * @param  compensation the work undoing it, never {@code null}.
     * @return              the step, never {@code null}.
     */
    public static SagaStep compensatable(final String name, final SagaAction action, final SagaAction compensation) {

        return new SagaStep(name, SagaStepKind.COMPENSATABLE, action, compensation);
    }

    /**
     * Creates the pivot step — the point of no return.
     *
     * @param  name   the step's stable name, never {@code null}.
     * @param  action the forward work, never {@code null}.
     * @return        the step, never {@code null}.
     */
    public static SagaStep pivot(final String name, final SagaAction action) {

        return new SagaStep(name, SagaStepKind.PIVOT, action, null);
    }

    /**
     * Creates a retriable step, which runs after the pivot and must
     * eventually succeed.
     *
     * @param  name   the step's stable name, never {@code null}.
     * @param  action the forward work, never {@code null}.
     * @return        the step, never {@code null}.
     */
    public static SagaStep retriable(final String name, final SagaAction action) {

        return new SagaStep(name, SagaStepKind.RETRIABLE, action, null);
    }

    /**
     * Returns the compensation, if this step has one.
     *
     * @return the compensation, or empty for a pivot or retriable step.
     */
    public Optional<SagaAction> compensationIfAny() {

        return Optional.ofNullable(compensation);
    }
}
