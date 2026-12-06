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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.consumer;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging.DefaultInboundEventMessageMapper;

/**
 * Registers the default {@link InboundEventMessageMapper} so generated
 * message consumers rebuild models through the application's chosen
 * serializer.
 *
 * <p>
 * Activated when the broker-neutral message-driven input runtime is on
 * the classpath. It orders after the serializer auto-configurations so
 * the {@link BaseSerializer} bean is present when the mapper is built,
 * and backs off if the application supplies its own mapper. The
 * consumer beans that use this mapper are generated per entity and
 * bound to broker destinations by Spring Cloud Stream — the binder
 * (Kafka or RabbitMQ) is a runtime dependency choice, so nothing here
 * names a broker.
 * </p>
 *
 * <p>
 * It also registers the {@link MessagingPrincipal} the consumers write as,
 * from {@code ultima-nexus.messaging.consumer.principal.*}. A broker message
 * carries no principal the consumer could trust, so the deployment names one
 * explicitly; unconfigured, it holds no role and no restricted field is
 * accepted from a message.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    InboundEventMessageMapper
 * @see    DefaultInboundEventMessageMapper
 * @since  0.9.0
 */
@AutoConfiguration(afterName = {
    EventConsumerAutoConfig.JACKSON_SERIALIZER_CONFIG, EventConsumerAutoConfig.DSLJSON_SERIALIZER_CONFIG
})
@ConditionalOnClass(DefaultInboundEventMessageMapper.class)
@EnableConfigurationProperties(EventConsumerProperties.class)
public class EventConsumerAutoConfig {

    /** FQN of the Jackson serializer auto-configuration ordered before this one. */
    static final String JACKSON_SERIALIZER_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer.JacksonSerializerAutoConfig";

    /** FQN of the DSL-JSON serializer auto-configuration ordered before this one. */
    static final String DSLJSON_SERIALIZER_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig";

    /**
     * Registers the default inbound mapper deserializing through the
     * application's serializer.
     *
     * <p>
     * {@code EventMessage.payload()} is a {@code String}, so this mapper
     * needs a text serializer specifically. An application serializing to
     * bytes (DSL-JSON) has no such bean, and without the condition below the
     * context fails to start with an unsatisfied dependency rather than
     * simply leaving the default mapper unregistered.
     * </p>
     *
     * @param  serializer the application's chosen serializer.
     * @return            the default inbound mapper.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(parameterizedContainer = BaseSerializer.class, value = String.class)
    public InboundEventMessageMapper ultimaNexusInboundEventMessageMapper(final BaseSerializer<String> serializer) {

        return new DefaultInboundEventMessageMapper(serializer);
    }

    /**
     * Registers the service principal the generated consumers write as.
     *
     * @param  properties the consumer configuration naming the principal.
     * @return            the configured principal, holding no role unless
     *                    the deployment grants some.
     */
    @Bean
    @ConditionalOnMissingBean
    public MessagingPrincipal ultimaNexusMessagingPrincipal(final EventConsumerProperties properties) {

        return properties.principal().toMessagingPrincipal();
    }
}
