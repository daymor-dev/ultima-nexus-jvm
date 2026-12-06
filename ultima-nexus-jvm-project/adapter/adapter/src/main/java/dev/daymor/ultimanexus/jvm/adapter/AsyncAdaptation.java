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

package dev.daymor.ultimanexus.jvm.adapter;

/**
 * Shared handling of an input adaptation that stops early on the
 * asynchronous write path.
 *
 * <p>
 * The asynchronous write variants ({@code saveModelFrom},
 * {@code saveAllModelsFrom}, {@code updateModelsFilteredFrom}, …) fold the
 * input adapter's result: the continue branch persists the model, while the
 * stop branch — a short-circuit such as a failed input mapping — has no model
 * to return. Off the request thread there is no response to write, so a stop
 * is surfaced as a failure the dispatcher records on the job. Centralising the
 * stop handling keeps the single-entity and bulk async variants consistent.
 * </p>
 *
 * {@snippet :
 * return saveAllInputAdapters().adapt(request)
 *     .fold(modelRequest -> saveAllModels(modelRequest, limits, representation), AsyncAdaptation::stopped);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AsyncAdaptation {

    private AsyncAdaptation() {

        // Not instantiable
    }

    /**
     * Surfaces an early-stopped input adaptation as a failure for the
     * asynchronous write path.
     *
     * @param  <T>                             the result type the caller expected.
     * @param  <OUT>                           the stop value's type (an unused response shape).
     * @param  stopped                         the value the input adapter stopped with.
     * @return                                 never returns normally.
     * @throws AsyncAdaptationStoppedException always.
     */
    public static <T, OUT> T stopped(final OUT stopped) {

        throw new AsyncAdaptationStoppedException(String.valueOf(stopped));
    }
}
