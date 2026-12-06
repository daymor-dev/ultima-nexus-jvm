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
 * Reactive peer of {@link SagaAction} — one unit of saga work that
 * completes asynchronously.
 *
 * <p>
 * A saga step is almost always a call to another service, which on the
 * reactive stack is exactly the work that must not block an event loop.
 * Returning a publisher keeps the step inside the reactive chain the
 * saga is assembled from.
 * </p>
 *
 * <p>
 * Failure arrives as {@code onError} rather than a thrown exception, so
 * a step that fails after its I/O has begun is reported the same way as
 * one that fails immediately. The publisher type is
 * {@code java.util.concurrent.Flow} so the application layer stays free
 * of any reactive-library dependency.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSagaAction reserve = context -> JdkFlowAdapter.publisherToFlowPublisher(
 *     inventory.reserve(context.require("sku", String.class)).map(id -> context.with("reservationId", id)));
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaAction
 * @see    ReactiveSagaStep
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveSagaAction {

    /**
     * Performs the work, emitting the context the next step sees.
     *
     * @param  context what every preceding step published, never
     *                 {@code null}.
     * @return         a publisher emitting exactly one context, never
     *                 {@code null}; it signals {@code onError} when the
     *                 work fails, which asks the coordinator to
     *                 compensate.
     */
    Flow.Publisher<SagaContext> execute(SagaContext context);
}
