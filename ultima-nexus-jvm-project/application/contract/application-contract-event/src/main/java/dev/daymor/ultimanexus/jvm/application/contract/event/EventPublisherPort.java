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

/**
 * Outbound port the generated service layer calls to publish a
 * domain {@link EntityEvent}.
 *
 * <p>
 * The single seam between the framework's event-publishing weave and
 * whichever delivery backend is active. The default in-process
 * implementation forwards to Spring's {@code ApplicationEventPublisher};
 * broker-backed implementations forward to a message queue. The
 * generated service depends only on this port, so swapping the
 * backend never touches generated code.
 * </p>
 *
 * <p>
 * The publish call is made from inside the open write transaction.
 * The delivery timing relative to commit is governed by the consumer
 * (typically {@code @TransactionalEventListener} keyed to an
 * {@link EventPhase}), not by this port.
 * </p>
 *
 * {@snippet :
 * EventPublisherPort publisher = ...;
 * Company saved = repository.save(company);
 * publisher.publish(new CompanyCreatedEvent(saved));
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityEvent
 * @since  0.9.0
 */
@FunctionalInterface
public interface EventPublisherPort {

    /**
     * Publishes a domain event to the active delivery backend.
     *
     * @param event the entity event to publish, never {@code null}
     * @param <E>   the entity type carried by the event
     */
    <E> void publish(EntityEvent<E> event);
}
