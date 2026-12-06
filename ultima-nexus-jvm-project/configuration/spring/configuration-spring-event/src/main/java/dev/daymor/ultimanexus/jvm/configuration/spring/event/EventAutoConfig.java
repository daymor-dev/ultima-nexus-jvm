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

package dev.daymor.ultimanexus.jvm.configuration.spring.event;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.event.SpringEventPublisher;

/**
 * Spring Boot auto-configuration that wires the framework's
 * domain-event publishing.
 *
 * <p>
 * Registers the in-process {@link SpringEventPublisher} as the default
 * {@link EventPublisherPort} so a generated service annotated through
 * {@code @Events} has a publisher to inject. The bean is conditional
 * on the absence of an application-supplied publisher, so a broker
 * backend or a custom implementation transparently takes over by
 * declaring its own {@code EventPublisherPort}. The
 * {@code ultima-nexus.events.*} properties select the delivery backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(EventProperties.class)
public class EventAutoConfig {

    /**
     * Registers the default in-process event publisher forwarding to
     * Spring's {@link ApplicationEventPublisher}.
     *
     * @param  applicationEventPublisher the Spring publisher events are
     *                                   forwarded to.
     * @return                           the in-process event publisher
     *                                   port.
     */
    @Bean
    @ConditionalOnMissingBean
    public EventPublisherPort ultimaNexusEventPublisher(final ApplicationEventPublisher applicationEventPublisher) {

        return new SpringEventPublisher(applicationEventPublisher);
    }
}
