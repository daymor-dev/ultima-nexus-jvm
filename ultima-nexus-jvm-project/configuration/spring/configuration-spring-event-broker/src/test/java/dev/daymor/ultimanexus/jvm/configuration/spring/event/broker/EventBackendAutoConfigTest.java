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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.event.kafka.KafkaEventPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.EventOutboxPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.event.rabbitmq.RabbitEventPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.health.OutboxHealthIndicator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;

/**
 * Context-runner tests for {@link EventBackendAutoConfig} verifying the
 * {@code ultima-nexus.events.backend} selector wires the matching
 * publisher and backs off cleanly when a driver is absent.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EventBackendAutoConfigTest {

    /** Property key selecting the delivery backend. */
    private static final String BACKEND_KEY = "ultima-nexus.events.backend";

    /** Property line selecting the Kafka backend. */
    private static final String KAFKA_BACKEND = BACKEND_KEY + "=kafka";

    /** Property line selecting the outbox backend. */
    private static final String OUTBOX_BACKEND = BACKEND_KEY + "=outbox";

    /** Context runner loading the backend selector over stub broker beans. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventBackendAutoConfig.class))
            .withUserConfiguration(StubBeans.class);

    @Test
    void shouldRegisterTheMessageMapperWhenBackendSelected() {

        runner.withPropertyValues(KAFKA_BACKEND)
            .run(context -> assertThat(context).as("mapper bean").hasSingleBean(EventMessageMapper.class));
    }

    @Test
    void shouldNotRegisterMapperOrPublisherWhenBackendUnset() {

        runner.run(context -> {

            assertThat(context).as("no mapper by default").doesNotHaveBean(EventMessageMapper.class);
            assertThat(context).as("no external publisher by default").doesNotHaveBean(EventPublisherPort.class);
        });
    }

    @Test
    void shouldRegisterKafkaPublisherWhenBackendKafka() {

        runner.withPropertyValues(KAFKA_BACKEND)
            .run(context -> assertThat(context.getBean(EventPublisherPort.class)).as("kafka publisher")
                .isInstanceOf(KafkaEventPublisher.class));
    }

    @Test
    void shouldRegisterRabbitPublisherWhenBackendRabbitmq() {

        runner.withPropertyValues(BACKEND_KEY + "=rabbitmq")
            .run(context -> assertThat(context.getBean(EventPublisherPort.class)).as("rabbit publisher")
                .isInstanceOf(RabbitEventPublisher.class));
    }

    @Test
    void shouldRegisterOutboxPublisherWhenBackendOutbox() {

        runner.withPropertyValues(OUTBOX_BACKEND)
            .run(context -> assertThat(context.getBean(EventPublisherPort.class)).as("outbox publisher")
                .isInstanceOf(EventOutboxPublisher.class));
    }

    @Test
    void shouldRegisterOutboxHealthIndicatorWhenBackendOutbox() {

        runner.withPropertyValues(OUTBOX_BACKEND)
            .run(context -> assertThat(context).as("outbox health indicator")
                .hasSingleBean(OutboxHealthIndicator.class));
    }

    @Configuration(proxyBeanMethods = false)
    static class StubBeans {

        /**
         * Stub serializer the mapper is wired against.
         *
         * @return a no-op string serializer.
         */
        @Bean
        BaseSerializer<String> serializer() {

            return new StubSerializer();
        }

        /**
         * Stub Kafka template so the Kafka backend can wire.
         *
         * @return a mock Kafka template.
         */
        @Bean
        @SuppressWarnings("unchecked")
        KafkaTemplate<String, String> kafkaTemplate() {

            return new KafkaTemplate<>(mock(ProducerFactory.class));
        }

        /**
         * Stub Rabbit template so the RabbitMQ backend can wire.
         *
         * @return a Rabbit template over a mock connection factory.
         */
        @Bean
        RabbitTemplate rabbitTemplate() {

            return new RabbitTemplate(mock(CachingConnectionFactory.class));
        }

        /**
         * Stub data source so the outbox backend can wire. Deep stubs let its
         * connection tolerate the outbox schema initializer's startup DDL, which
         * the wiring test does not otherwise exercise.
         *
         * @return a mock data source over a tolerant connection.
         */
        @Bean
        DataSource dataSource() {

            return mock(DataSource.class, RETURNS_DEEP_STUBS);
        }
    }

    private static final class StubSerializer implements BaseSerializer<String> {

        @Override
        public String serialize(final @Nullable Object object) {

            return "";
        }

        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            return null;
        }
    }
}
