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

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.event.broker.DefaultEventMessageMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Testcontainers integration test proving {@link RabbitEventPublisher}
 * publishes a serialized {@link EntityEvent} to a real RabbitMQ broker.
 *
 * <p>
 * A {@link RabbitMQContainer} is wired as a {@link ServiceConnection} so
 * Spring Boot auto-configures the {@code RabbitTemplate} against it. A
 * topic exchange, queue, and binding are declared as beans; the
 * publisher sends a created event, and the test drains the bound queue
 * with Awaitility rather than sleeping.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(classes = RabbitEventPublisherIT.StubApplication.class)
class RabbitEventPublisherIT {

    /** Exchange the publisher and binding share. */
    private static final String EXCHANGE = "un.it.events";

    /** Queue bound to the exchange for the assertion. */
    private static final String QUEUE = "un.it.events.queue";

    /** Maximum wait for the asynchronous broker round-trip. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** Publisher under test, wired against the live broker. */
    @Autowired
    private EventPublisherPort publisher;

    /** Template used to drain the bound queue. */
    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void shouldPublishSerializedEventToBoundQueueWhenSendingEvent() {

        publisher.publish(new OrderCreatedEvent(new OrderRecord("order-42")));

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(rabbitTemplate.receiveAndConvert(QUEUE)).as("delivered payload")
                .isEqualTo("serialized:order-42"));
    }

    private record OrderRecord(String id) {

        public String getId() {

            return id;
        }
    }

    private record OrderCreatedEvent(OrderRecord entity) implements EntityEvent<OrderRecord> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }

    /**
     * Minimal Spring Boot application wiring the live RabbitMQ
     * container, the exchange / queue / binding, and the publisher.
     */
    @SpringBootApplication
    @TestConfiguration(proxyBeanMethods = false)
    static class StubApplication {

        /**
         * Starts a RabbitMQ container and exposes it as a service
         * connection so Spring Boot configures the template against it.
         *
         * @return the running RabbitMQ container.
         */
        @Bean
        @ServiceConnection
        @SuppressWarnings("resource")
        RabbitMQContainer rabbit() {

            return new RabbitMQContainer("rabbitmq:3.13-management");
        }

        /**
         * Declares the topic exchange the publisher targets.
         *
         * @return the topic exchange bean Spring AMQP auto-declares.
         */
        @Bean
        TopicExchange exchange() {

            return new TopicExchange(EXCHANGE);
        }

        /**
         * Declares the queue capturing published events.
         *
         * @return the durable queue bean Spring AMQP auto-declares.
         */
        @Bean
        Queue queue() {

            return new Queue(QUEUE);
        }

        /**
         * Binds the queue to the exchange for every created event.
         *
         * @param  queue    the capturing queue.
         * @param  exchange the publisher's exchange.
         * @return          the binding bean Spring AMQP auto-declares.
         */
        @Bean
        Binding binding(final Queue queue, final TopicExchange exchange) {

            return BindingBuilder.bind(queue).to(exchange).with("OrderRecord.created");
        }

        /**
         * Registers the publisher under test, serializing payloads with
         * a deterministic prefix so the assertion is exact.
         *
         * @param  template the auto-configured Rabbit template.
         * @return          the publisher under test.
         */
        @Bean
        EventPublisherPort eventPublisher(final RabbitTemplate template) {

            return new RabbitEventPublisher(template, new DefaultEventMessageMapper(new PrefixSerializer()), EXCHANGE);
        }
    }

    private static final class PrefixSerializer implements BaseSerializer<String> {

        @Override
        public String serialize(final @Nullable Object object) {

            return "serialized:" + ((OrderRecord) object).id();
        }

        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            return null;
        }
    }
}
