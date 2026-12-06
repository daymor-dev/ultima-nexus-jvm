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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.concurrent.Flow;

/**
 * Reactive outbound port the generated reactive output adapter calls to
 * publish a domain {@link EntityEvent} non-blockingly.
 *
 * <p>
 * The reactive peer of {@link EventPublisherPort}: instead of returning
 * {@code void}, it returns a {@link Flow.Publisher} that completes when the
 * event has been handed to the active delivery backend, so a reactive
 * output adapter running on a non-blocking event loop can compose the
 * publish into its pipeline without blocking. Like the blocking seam, the
 * generated reactive adapter depends only on this port, so swapping the
 * backend never touches generated code.
 * </p>
 *
 * <p>
 * The contract is the JDK-native {@link Flow.Publisher}, so the
 * application core depends on no reactive library; a backend bridges its
 * reactive publisher to {@code Flow.Publisher} at the boundary.
 * </p>
 *
 * {@snippet :
 * ReactiveEventPublisherPort publisher = ...;
 * Flow.Publisher<Item> saved = outputPort.save(item);
 * // the generated adapter chains: publish the event, then emit the saved model
 * }
 *
 * @author Malcolm Rozé
 * @see    EventPublisherPort
 * @see    EntityEvent
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveEventPublisherPort {

    /**
     * Publishes a domain event to the active delivery backend reactively.
     *
     * @param  event the entity event to publish, never {@code null}
     * @param  <E>   the entity type carried by the event
     * @return       a publisher completing when the event has been
     *               delivered to the backend, emitting no element
     */
    <E> Flow.Publisher<Void> publish(EntityEvent<E> event);
}
