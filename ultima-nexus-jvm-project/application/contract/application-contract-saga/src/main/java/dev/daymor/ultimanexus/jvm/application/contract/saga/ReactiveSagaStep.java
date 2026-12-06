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
 * Reactive peer of {@link SagaStep} — a forward action and its
 * compensation, both completing asynchronously.
 *
 * <p>
 * The same pairing and the same pivot rules as the blocking step; only
 * the action type differs. Keeping the structural validation identical
 * means a saga behaves the same on either stack, and only the execution
 * model changes.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSagaStep reserve = ReactiveSagaStep.compensatable("reserve-stock", reserve, release);
 *
 * ReactiveSagaStep capture = ReactiveSagaStep.pivot("capture-payment", capture);
 * }
 *
 * @param  name         the step's stable name, used in the durable log
 *                      and in diagnostics.
 * @param  kind         how the step behaves when a later step fails.
 * @param  action       the forward work.
 * @param  compensation the work undoing the action, or {@code null} for a
 *                      pivot or retriable step.
 * @author              Malcolm Rozé
 * @see                 SagaStep
 * @see                 ReactiveSagaCoordinatorPort
 * @since               0.9.0
 */
public record ReactiveSagaStep(
    String name, SagaStepKind kind, ReactiveSagaAction action, @Nullable ReactiveSagaAction compensation) {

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
    public ReactiveSagaStep {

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
    public static ReactiveSagaStep compensatable(
        final String name, final ReactiveSagaAction action, final ReactiveSagaAction compensation) {

        return new ReactiveSagaStep(name, SagaStepKind.COMPENSATABLE, action, compensation);
    }

    /**
     * Creates the pivot step — the point of no return.
     *
     * @param  name   the step's stable name, never {@code null}.
     * @param  action the forward work, never {@code null}.
     * @return        the step, never {@code null}.
     */
    public static ReactiveSagaStep pivot(final String name, final ReactiveSagaAction action) {

        return new ReactiveSagaStep(name, SagaStepKind.PIVOT, action, null);
    }

    /**
     * Creates a retriable step, which runs after the pivot and must
     * eventually succeed.
     *
     * @param  name   the step's stable name, never {@code null}.
     * @param  action the forward work, never {@code null}.
     * @return        the step, never {@code null}.
     */
    public static ReactiveSagaStep retriable(final String name, final ReactiveSagaAction action) {

        return new ReactiveSagaStep(name, SagaStepKind.RETRIABLE, action, null);
    }

    /**
     * Returns the compensation, if this step has one.
     *
     * @return the compensation, or empty for a pivot or retriable step.
     */
    public Optional<ReactiveSagaAction> compensationIfAny() {

        return Optional.ofNullable(compensation);
    }
}
