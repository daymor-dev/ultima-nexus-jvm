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

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link RabbitEventPublisher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RabbitEventPublisherTest {

    /** Exchange the publisher is configured with. */
    private static final String EXCHANGE = "ultima-nexus.events";

    /** Stringified entity id the message carries. */
    private static final String ENTITY_ID = "id-1";

    /** Serialized payload the message carries. */
    private static final String PAYLOAD = "payload";

    /** Mock Rabbit template the publisher sends through. */
    @Mock
    private RabbitTemplate rabbitTemplate;

    /** Mock mapper flattening events to messages. */
    @Mock
    private EventMessageMapper mapper;

    @Test
    void shouldSendToExchangeWithEntityTypeAndChangeRoutingKeyWhenPublishing() {

        final RabbitEventPublisher publisher = new RabbitEventPublisher(rabbitTemplate, mapper, EXCHANGE);
        final SampleDeletedEvent event = new SampleDeletedEvent("company-snapshot");
        final EventMessage message
            = new EventMessage(EventType.DELETED, "Company", ENTITY_ID, PAYLOAD, Instant.parse("2026-01-01T00:00:00Z"));
        given(mapper.toMessage(event)).willReturn(message);

        publisher.publish(event);

        then(rabbitTemplate).should().convertAndSend(EXCHANGE, "Company.deleted", PAYLOAD);
    }

    @Test
    void shouldRejectNullTemplateWhenConstructed() {

        assertThatThrownBy(() -> new RabbitEventPublisher(null, mapper, EXCHANGE)).as("null template rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("rabbitTemplate");
    }

    private record SampleDeletedEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.DELETED;
        }
    }
}
