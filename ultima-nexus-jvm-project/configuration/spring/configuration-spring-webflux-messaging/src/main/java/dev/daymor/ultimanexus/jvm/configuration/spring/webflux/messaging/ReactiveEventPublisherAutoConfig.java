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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.messaging;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveEventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging.SpringReactiveEventPublisher;

/**
 * Spring Boot auto-configuration that wires the framework's reactive
 * domain-event publishing.
 *
 * <p>
 * Registers the in-process {@link SpringReactiveEventPublisher} as the
 * default {@link ReactiveEventPublisherPort} so a generated reactive
 * messaging output adapter — a database-free reactive producer — has a
 * non-blocking publisher to inject. The bean is conditional on the absence
 * of an application-supplied publisher, so a reactive broker backend or a
 * custom implementation transparently takes over by declaring its own
 * {@code ReactiveEventPublisherPort}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveEventPublisherPort
 * @since  0.9.0
 */
@AutoConfiguration
public class ReactiveEventPublisherAutoConfig {

    /**
     * Registers the default in-process reactive event publisher
     * forwarding to Spring's {@link ApplicationEventPublisher}.
     *
     * @param  applicationEventPublisher the Spring publisher events are
     *                                   forwarded to.
     * @return                           the in-process reactive event
     *                                   publisher port.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveEventPublisherPort ultimaNexusReactiveEventPublisher(
        final ApplicationEventPublisher applicationEventPublisher) {

        return new SpringReactiveEventPublisher(applicationEventPublisher);
    }
}
