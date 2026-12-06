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
 * What happened to one step of a saga.
 *
 * <p>
 * Recorded per step in the durable log, which is what makes a saga
 * answerable after the fact: which steps took effect, which were undone,
 * and which one broke the transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SagaStepRecord
 * @since  0.9.0
 */
public enum StepStatus {

    /** The step has not run yet. */
    PENDING,

    /** The step is executing. */
    RUNNING,

    /** The step committed and its effect stands. */
    COMMITTED,

    /** The step threw; nothing it intended took effect. */
    FAILED,

    /** The step committed and was later undone by its compensation. */
    COMPENSATED,

    /**
     * The step committed but its compensation failed, so the effect
     * stands unintentionally.
     *
     * <p>
     * The status that identifies exactly which effect was left behind
     * when a saga ends in {@link SagaStatus#COMPENSATION_FAILED}.
     * </p>
     */
    COMPENSATION_FAILED
}
