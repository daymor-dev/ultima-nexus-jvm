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

package dev.daymor.ultimanexus.jvm.infrastructure.event.rabbitmq;

import java.util.Locale;
import java.util.Objects;

import org.springframework.amqp.rabbit.core.RabbitTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;

/**
 * RabbitMQ-backed {@link EventPublisherPort} that sends each domain
 * event to a configurable exchange through Spring Boot's
 * auto-configured {@link RabbitTemplate}.
 *
 * <p>
 * The event is first flattened to an {@link EventMessage} by the shared
 * {@link EventMessageMapper} — serializing the entity through the
 * application's chosen serializer — then sent to the configured exchange
 * with a routing key of {@code <entityType>.<change>} (the change kind
 * lower-cased, e.g. {@code Company.created}). A topic exchange lets a
 * consumer bind to one entity type ({@code Company.*}), one change kind
 * ({@code *.deleted}), or everything ({@code #}).
 * </p>
 *
 * {@snippet :
 * EventPublisherPort publisher = new RabbitEventPublisher(rabbitTemplate, mapper, "ultima-nexus.events");
 * publisher.publish(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    EventPublisherPort
 * @see    EventMessageMapper
 * @since  0.9.0
 */
public final class RabbitEventPublisher implements EventPublisherPort, EventMessagePublisher {

    /** Template the serialized payload is sent through. */
    private final RabbitTemplate rabbitTemplate;

    /** Mapper flattening an event into its serialized wire shape. */
    private final EventMessageMapper mapper;

    /** Exchange the message is published to. */
    private final String exchange;

    /**
     * Creates a publisher sending through the given template.
     *
     * @param rabbitTemplate the auto-configured Rabbit template, never
     *                       {@code null}.
     * @param mapper         the event-to-message mapper, never
     *                       {@code null}.
     * @param exchange       the exchange the message is published to,
     *                       never {@code null}.
     */
    public RabbitEventPublisher(
        final RabbitTemplate rabbitTemplate, final EventMessageMapper mapper, final String exchange) {

        this.rabbitTemplate = Objects.requireNonNull(rabbitTemplate, "rabbitTemplate");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.exchange = Objects.requireNonNull(exchange, "exchange");
    }

    @Override
    public <E> void publish(final EntityEvent<E> event) {

        send(mapper.toMessage(event));
    }

    @Override
    public void send(final EventMessage message) {

        final String routingKey = message.entityType() + '.' + message.type().name().toLowerCase(Locale.ROOT);

        rabbitTemplate.convertAndSend(exchange, routingKey, message.payload());
    }
}
