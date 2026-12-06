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

/**
 * How a {@link SagaStep} behaves when a later step of the saga fails.
 *
 * <p>
 * A saga is not uniformly reversible, and treating it as though it were
 * is the usual way a distributed transaction ends up half-applied. Steps
 * before the point of no return can be undone; the step that crosses it
 * cannot; steps after it have nothing left to fall back to and must be
 * driven to completion instead.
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
     * The default. Reserving stock or placing a hold on funds belongs
     * here: each has a business action that reverses it, named by
     * {@link SagaStep#compensate()}.
     * </p>
     */
    COMPENSATABLE,

    /**
     * The step crosses the point of no return.
     *
     * <p>
     * Once it commits, the steps before it are never undone and the
     * steps after it are retried until they succeed. Capturing a payment
     * is the canonical example. A saga declares at most one pivot; if
     * the pivot itself fails, everything before it compensates as usual
     * because the crossing did not happen.
     * </p>
     */
    PIVOT,

    /**
     * The step runs after the point of no return and must eventually
     * succeed.
     *
     * <p>
     * Retried rather than compensated, because the pivot already
     * committed and there is nothing left to unwind. Scheduling delivery
     * for an order whose payment was captured belongs here.
     * </p>
     */
    RETRIABLE
}
