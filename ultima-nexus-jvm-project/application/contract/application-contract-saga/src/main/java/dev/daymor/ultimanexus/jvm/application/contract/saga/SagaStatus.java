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
 * How a saga execution ended, or that it has not ended yet.
 *
 * <p>
 * The three terminal outcomes are deliberately distinct. A saga that
 * completed and a saga that undid itself cleanly are both consistent
 * states and neither needs attention; a saga whose compensation itself
 * failed is neither, and is the one case a human has to look at. Folding
 * that last case into a generic failure is how inconsistent state goes
 * unnoticed.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SagaResult
 * @since  0.9.0
 */
public enum SagaStatus {

    /** Steps are still executing. */
    RUNNING,

    /** Every step committed; the transaction is complete. */
    COMPLETED,

    /** Compensations are unwinding after a step failed. */
    COMPENSATING,

    /**
     * A step failed and every committed step was undone.
     *
     * <p>
     * The transaction did not happen, and the system is consistent —
     * the intended outcome of a failure, not an error state.
     * </p>
     */
    COMPENSATED,

    /**
     * A step failed and at least one compensation also failed.
     *
     * <p>
     * The only status that needs human attention: some steps committed
     * and could not be undone, so the system is left partially applied.
     * The log records which compensation failed and why.
     * </p>
     */
    COMPENSATION_FAILED;

    /**
     * Returns whether the saga has finished, however it finished.
     *
     * @return {@code true} when no further step or compensation will
     *         run.
     */
    public boolean isTerminal() {

        return this == COMPLETED || this == COMPENSATED || this == COMPENSATION_FAILED;
    }

    /**
     * Returns whether the saga left the system consistent.
     *
     * <p>
     * True when the transaction either fully happened or fully did not.
     * </p>
     *
     * @return {@code true} when consistent.
     */
    public boolean isConsistent() {

        return this == COMPLETED || this == COMPENSATED;
    }
}
