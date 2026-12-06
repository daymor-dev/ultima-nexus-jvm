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

import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventTenantProvider;
import dev.daymor.ultimanexus.jvm.configuration.spring.event.EventAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.event.broker.DefaultEventMessageMapper;
import dev.daymor.ultimanexus.jvm.infrastructure.event.kafka.KafkaEventPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.EventOutboxPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxRelay;
import dev.daymor.ultimanexus.jvm.infrastructure.event.outbox.OutboxSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.event.rabbitmq.RabbitEventPublisher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.health.OutboxHealthIndicator;

/**
 * Spring Boot auto-configuration selecting the domain-event delivery
 * backend from {@code ultima-nexus.events.backend}.
 *
 * <p>
 * The base auto-configuration registers the in-process Spring publisher
 * as the default {@link EventPublisherPort}; this configuration
 * replaces it when {@code backend} names an external transport. The
 * shared {@link EventMessageMapper} is registered first
 * ({@link ConditionalOnMissingBean}, wired to the application's
 * {@link BaseSerializer}) so every broker serializes through the
 * application's chosen serializer.
 * </p>
 *
 * <p>
 * Each external backend lives in a nested configuration guarded by
 * {@link ConditionalOnClass}, so the context starts cleanly when a
 * broker driver is absent. The outbox configuration additionally
 * enables scheduling and registers the relay only when a broker
 * {@link EventMessagePublisher} is present to forward to.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventBrokerProperties
 * @since  0.9.0
 */
@AutoConfiguration(before = EventAutoConfig.class, afterName = {
    EventBackendAutoConfig.JACKSON_SERIALIZER_CONFIG, EventBackendAutoConfig.DSLJSON_SERIALIZER_CONFIG
})
@ConditionalOnClass(EventMessageMapper.class)
@EnableConfigurationProperties(EventBrokerProperties.class)
@SuppressWarnings("checkstyle:HideUtilityClassConstructor")
public class EventBackendAutoConfig {

    /** Root prefix of the framework's event configuration properties. */
    static final String PROPERTY_PREFIX = "ultima-nexus.events";

    /** FQN of the Jackson serializer auto-config — ordered before this one so the serializer bean exists. */
    static final String JACKSON_SERIALIZER_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer.JacksonSerializerAutoConfig";

    /** FQN of the DSL-JSON serializer auto-config — ordered before this one so the serializer bean exists. */
    static final String DSLJSON_SERIALIZER_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig";

    /** The {@code backend} selector property name under {@link #PROPERTY_PREFIX}. */
    private static final String BACKEND_PROPERTY = "backend";

    /** The {@code outbox} backend selector value. */
    private static final String OUTBOX_BACKEND = "outbox";

    /**
     * Builds the shared event-message mapper, wiring the tenant provider
     * the tenancy runtime contributes (or a no-tenant provider when
     * tenancy is absent) so every broker backend stamps the tenant the
     * same way.
     *
     * @param  serializer     the application's chosen serializer.
     * @param  tenantProvider the optional contributed tenant provider.
     * @return                the default event-message mapper.
     */
    private static EventMessageMapper mapperWithTenant(
        final BaseSerializer<String> serializer, final ObjectProvider<EventTenantProvider> tenantProvider) {

        return new DefaultEventMessageMapper(serializer, Clock.systemUTC(),
            tenantProvider.getIfAvailable(EventTenantProvider::none));
    }

    /**
     * Nested configuration registering the Kafka backend, activated
     * only when {@code spring-kafka} is on the classpath and
     * {@code ultima-nexus.events.backend=kafka}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        KafkaTemplate.class, KafkaEventPublisher.class
    })
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = BACKEND_PROPERTY, havingValue = "kafka")
    static class KafkaBackendConfiguration {

        /**
         * Registers the mapper flattening events through the
         * application's serializer, stamping each message with the
         * publishing thread's tenant when the tenancy runtime contributes
         * an {@link EventTenantProvider}.
         *
         * @param  serializer     the application's chosen serializer.
         * @param  tenantProvider the optional tenant provider, present
         *                        only when the tenancy runtime is active.
         * @return                the default event-message mapper.
         */
        @Bean
        @ConditionalOnMissingBean
        EventMessageMapper ultimaNexusEventMessageMapper(
            final BaseSerializer<String> serializer, final ObjectProvider<EventTenantProvider> tenantProvider) {

            return mapperWithTenant(serializer, tenantProvider);
        }

        /**
         * Registers the Kafka publisher as the active backend.
         *
         * @param  kafkaTemplate the auto-configured Kafka template.
         * @param  mapper        the event-message mapper.
         * @param  properties    the resolved routing properties.
         * @return               the Kafka-backed publisher.
         */
        @Bean
        @ConditionalOnMissingBean(EventPublisherPort.class)
        EventPublisherPort ultimaNexusKafkaEventPublisher(
            final KafkaTemplate<String, String> kafkaTemplate, final EventMessageMapper mapper,
            final EventBrokerProperties properties) {

            return new KafkaEventPublisher(kafkaTemplate, mapper, properties.kafka().topicPrefix());
        }
    }

    /**
     * Nested configuration registering the RabbitMQ backend, activated
     * only when {@code spring-rabbit} is on the classpath and
     * {@code ultima-nexus.events.backend=rabbitmq}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        RabbitTemplate.class, RabbitEventPublisher.class
    })
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = BACKEND_PROPERTY, havingValue = "rabbitmq")
    static class RabbitBackendConfiguration {

        /**
         * Registers the mapper flattening events through the
         * application's serializer, stamping each message with the
         * publishing thread's tenant when the tenancy runtime contributes
         * an {@link EventTenantProvider}.
         *
         * @param  serializer     the application's chosen serializer.
         * @param  tenantProvider the optional tenant provider, present
         *                        only when the tenancy runtime is active.
         * @return                the default event-message mapper.
         */
        @Bean
        @ConditionalOnMissingBean
        EventMessageMapper ultimaNexusEventMessageMapper(
            final BaseSerializer<String> serializer, final ObjectProvider<EventTenantProvider> tenantProvider) {

            return mapperWithTenant(serializer, tenantProvider);
        }

        /**
         * Registers the RabbitMQ publisher as the active backend.
         *
         * @param  rabbitTemplate the auto-configured Rabbit template.
         * @param  mapper         the event-message mapper.
         * @param  properties     the resolved routing properties.
         * @return                the RabbitMQ-backed publisher.
         */
        @Bean
        @ConditionalOnMissingBean(EventPublisherPort.class)
        EventPublisherPort ultimaNexusRabbitEventPublisher(
            final RabbitTemplate rabbitTemplate, final EventMessageMapper mapper,
            final EventBrokerProperties properties) {

            return new RabbitEventPublisher(rabbitTemplate, mapper, properties.rabbitmq().exchange());
        }
    }

    /**
     * Nested configuration registering the transactional-outbox
     * backend, activated only when Spring JDBC and the outbox publisher
     * are on the classpath and
     * {@code ultima-nexus.events.backend=outbox}. The relay is polled by
     * {@link OutboxRelayScheduleAutoConfig}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({
        JdbcTemplate.class, EventOutboxPublisher.class
    })
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = BACKEND_PROPERTY, havingValue = OUTBOX_BACKEND)
    static class OutboxBackendConfiguration {

        /**
         * Registers the mapper flattening events through the
         * application's serializer, stamping each message with the
         * publishing thread's tenant when the tenancy runtime contributes
         * an {@link EventTenantProvider}.
         *
         * @param  serializer     the application's chosen serializer.
         * @param  tenantProvider the optional tenant provider, present
         *                        only when the tenancy runtime is active.
         * @return                the default event-message mapper.
         */
        @Bean
        @ConditionalOnMissingBean
        EventMessageMapper ultimaNexusEventMessageMapper(
            final BaseSerializer<String> serializer, final ObjectProvider<EventTenantProvider> tenantProvider) {

            return mapperWithTenant(serializer, tenantProvider);
        }

        /**
         * Provisions the {@code un_event_outbox} table the outbox backend
         * writes to, created only when this backend is active and
         * {@code ultima-nexus.events.outbox.initialize-schema} is not
         * {@code false}. It runs once the database is initialized, so a
         * migration tool that owns the table has created it first; the DDL is
         * idempotent, so the create is then skipped.
         *
         * @param  dataSource the application's data source.
         * @return            the outbox-schema initializer.
         */
        @Bean
        @ConditionalOnProperty(prefix = PROPERTY_PREFIX + ".outbox", name = "initialize-schema", matchIfMissing = true)
        @ConditionalOnMissingBean
        OutboxSchemaInitializer ultimaNexusOutboxSchemaInitializer(final DataSource dataSource) {

            return new OutboxSchemaInitializer(new JdbcTemplate(dataSource));
        }

        /**
         * Registers the outbox publisher as the active backend, writing
         * events to {@code un_event_outbox} in the write transaction.
         *
         * @param  dataSource the application's data source.
         * @param  mapper     the event-message mapper.
         * @return            the outbox-backed publisher.
         */
        @Bean
        @ConditionalOnMissingBean(EventPublisherPort.class)
        EventPublisherPort
            ultimaNexusOutboxEventPublisher(final DataSource dataSource, final EventMessageMapper mapper) {

            return new EventOutboxPublisher(new JdbcTemplate(dataSource), mapper);
        }

        /**
         * Registers the relay forwarding persisted rows to the broker,
         * only when a broker {@link EventMessagePublisher} is present.
         *
         * @param  dataSource         the application's data source.
         * @param  transactionManager the transaction manager the drain
         *                            runs under.
         * @param  delegate           the broker the rows are forwarded
         *                            to.
         * @param  properties         the resolved relay properties.
         * @return                    the configured relay.
         */
        @Bean
        @ConditionalOnBean(EventMessagePublisher.class)
        OutboxRelay ultimaNexusOutboxRelay(
            final DataSource dataSource, final PlatformTransactionManager transactionManager,
            final EventMessagePublisher delegate, final EventBrokerProperties properties) {

            return new OutboxRelay(new JdbcTemplate(dataSource), transactionManager, delegate,
                properties.outbox().batchSize());
        }
    }

    /**
     * Registers the outbox readiness health contributor, reporting
     * {@code DOWN} when the unprocessed backlog reaches the configured
     * threshold.
     *
     * <p>
     * Isolated in its own configuration class gated by the string form of
     * {@code @ConditionalOnClass} so the {@link OutboxHealthIndicator} type is
     * never loaded — and so the {@code @Bean} method's return type is never
     * introspected — when {@code spring-health} is absent from the classpath.
     * A class-literal condition on the bean method itself would fail with a
     * {@code NoClassDefFoundError} during bean-type deduction; the
     * string-named class condition on the enclosing class avoids that.
     * </p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "dev.daymor.ultimanexus.jvm.infrastructure.spring.health.OutboxHealthIndicator")
    @ConditionalOnProperty(prefix = PROPERTY_PREFIX, name = BACKEND_PROPERTY, havingValue = OUTBOX_BACKEND)
    static class OutboxHealthConfiguration {

        /**
         * Registers the outbox readiness health contributor.
         *
         * @param  dataSource the application's data source.
         * @param  properties the resolved relay properties (for the backlog
         *                    threshold).
         * @return            the outbox health indicator.
         */
        @Bean
        @ConditionalOnMissingBean(name = "ultimaNexusOutboxHealthIndicator")
        OutboxHealthIndicator
            ultimaNexusOutboxHealthIndicator(final DataSource dataSource, final EventBrokerProperties properties) {

            return new OutboxHealthIndicator(new JdbcTemplate(dataSource), properties.outbox().healthThreshold());
        }
    }
}
