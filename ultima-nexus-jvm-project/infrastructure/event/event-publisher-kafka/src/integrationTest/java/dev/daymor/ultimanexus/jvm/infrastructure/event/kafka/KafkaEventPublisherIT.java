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

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.kafka.KafkaContainer;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.event.broker.DefaultEventMessageMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Testcontainers integration test proving {@link KafkaEventPublisher}
 * publishes a serialized {@link EntityEvent} to a real Kafka broker.
 *
 * <p>
 * A {@link KafkaContainer} is wired as a {@link ServiceConnection} so
 * Spring Boot auto-configures the {@code KafkaTemplate} against it. The
 * publisher sends a created event; a {@link KafkaListener} on the
 * derived topic captures the record value, and Awaitility waits for the
 * asynchronous delivery rather than sleeping.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(classes = KafkaEventPublisherIT.StubApplication.class, properties = {
    "ultima-nexus.events.kafka.topic-prefix=un.it.", "spring.kafka.consumer.auto-offset-reset=earliest",
    "spring.kafka.consumer.group-id=kafka-event-publisher-it"
})
class KafkaEventPublisherIT {

    /** Maximum wait for the asynchronous broker round-trip. */
    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    /** Topic the listener subscribes to — prefix plus entity type. */
    private static final String TOPIC = "un.it.OrderRecord";

    /** Records captured by the test listener. */
    private static final BlockingQueue<String> RECEIVED = new LinkedBlockingQueue<>();

    /** Publisher under test, wired against the live broker. */
    @Autowired
    private EventPublisherPort publisher;

    @Test
    void shouldPublishSerializedEventToDerivedTopicWhenSendingEvent() {

        publisher.publish(new OrderCreatedEvent(new OrderRecord("order-42")));

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(RECEIVED).as("delivered payload").contains("serialized:order-42"));
    }

    @KafkaListener(topics = TOPIC, groupId = "kafka-event-publisher-it")
    void capture(final String payload) {

        RECEIVED.add(payload);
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
     * Minimal Spring Boot application wiring the live Kafka container,
     * the publisher under test, and the capturing listener.
     */
    @SpringBootApplication
    @EnableKafka
    @TestConfiguration(proxyBeanMethods = false)
    static class StubApplication {

        /**
         * Starts a Kafka container and exposes it as a service
         * connection so Spring Boot configures the template against it.
         *
         * @return the running Kafka container.
         */
        @Bean
        @ServiceConnection
        @SuppressWarnings("resource")
        KafkaContainer kafka() {

            return new KafkaContainer("apache/kafka:3.8.0");
        }

        /**
         * Registers the publisher under test, serializing payloads with
         * a deterministic prefix so the assertion is exact.
         *
         * @param  template the auto-configured Kafka template.
         * @return          the publisher under test.
         */
        @Bean
        EventPublisherPort eventPublisher(final KafkaTemplate<String, String> template) {

            return new KafkaEventPublisher(template, new DefaultEventMessageMapper(new PrefixSerializer()), "un.it.");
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
