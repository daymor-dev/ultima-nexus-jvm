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

package dev.daymor.ultimanexus.jvm.infrastructure.event.kafka;

import java.util.Objects;

import org.springframework.kafka.core.KafkaTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;

/**
 * Kafka-backed {@link EventPublisherPort} that sends each domain event
 * to a per-entity-type topic through Spring Boot's auto-configured
 * {@link KafkaTemplate}.
 *
 * <p>
 * The event is first flattened to an {@link EventMessage} by the shared
 * {@link EventMessageMapper} — serializing the entity through the
 * application's chosen serializer — then sent to the topic
 * {@code <topicPrefix><entityType>}, keyed by the entity id so every
 * event for a given entity lands on the same partition and preserves
 * ordering. The serialized payload travels as the record value.
 * </p>
 *
 * {@snippet :
 * EventPublisherPort publisher = new KafkaEventPublisher(kafkaTemplate, mapper, "ultima-nexus.");
 * publisher.publish(new CompanyCreatedEvent(savedCompany));
 * }
 *
 * @author Malcolm Rozé
 * @see    EventPublisherPort
 * @see    EventMessageMapper
 * @since  0.9.0
 */
public final class KafkaEventPublisher implements EventPublisherPort, EventMessagePublisher {

    /** Template the serialized message value is sent through. */
    private final KafkaTemplate<String, String> kafkaTemplate;

    /** Mapper flattening an event into its serialized wire shape. */
    private final EventMessageMapper mapper;

    /** Prefix prepended to the entity type to form the topic name. */
    private final String topicPrefix;

    /**
     * Creates a publisher sending through the given template.
     *
     * @param kafkaTemplate the auto-configured Kafka template, never
     *                      {@code null}.
     * @param mapper        the event-to-message mapper, never
     *                      {@code null}.
     * @param topicPrefix   the prefix prepended to the entity type to
     *                      form the topic, never {@code null}.
     */
    public KafkaEventPublisher(
        final KafkaTemplate<String, String> kafkaTemplate, final EventMessageMapper mapper, final String topicPrefix) {

        this.kafkaTemplate = Objects.requireNonNull(kafkaTemplate, "kafkaTemplate");
        this.mapper = Objects.requireNonNull(mapper, "mapper");
        this.topicPrefix = Objects.requireNonNull(topicPrefix, "topicPrefix");
    }

    @Override
    public <E> void publish(final EntityEvent<E> event) {

        send(mapper.toMessage(event));
    }

    @Override
    public void send(final EventMessage message) {

        final String topic = topicPrefix + message.entityType();

        kafkaTemplate.send(topic, message.entityId(), message.payload());
    }
}
