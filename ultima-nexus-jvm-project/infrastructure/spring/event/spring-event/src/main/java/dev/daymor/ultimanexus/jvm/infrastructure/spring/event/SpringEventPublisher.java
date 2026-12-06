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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.event;

import org.springframework.context.ApplicationEventPublisher;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;

/**
 * In-process {@link EventPublisherPort} that forwards every domain
 * event to Spring's {@link ApplicationEventPublisher}.
 *
 * <p>
 * This is the default delivery backend. Because the generated service
 * calls {@link #publish(EntityEvent)} from inside the open write
 * transaction, a consumer annotated with
 * {@code @TransactionalEventListener} sees the event deferred to the
 * configured transaction phase — {@code AFTER_COMMIT} by default — so
 * it never reacts to a change the database rolled back. A plain
 * {@code @EventListener} receives the event synchronously at publish
 * time.
 * </p>
 *
 * {@snippet :
 * EventPublisherPort publisher = new SpringEventPublisher(applicationEventPublisher);
 * publisher.publish(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    EventPublisherPort
 * @since  0.9.0
 */
public final class SpringEventPublisher implements EventPublisherPort {

    /** The Spring publisher every event is forwarded to. */
    private final ApplicationEventPublisher delegate;

    /**
     * Creates a publisher forwarding to the given Spring publisher.
     *
     * @param delegate the Spring application event publisher, never
     *                 {@code null}
     */
    public SpringEventPublisher(final ApplicationEventPublisher delegate) {

        this.delegate = delegate;
    }

    @Override
    public <E> void publish(final EntityEvent<E> event) {

        delegate.publishEvent(event);
    }
}
