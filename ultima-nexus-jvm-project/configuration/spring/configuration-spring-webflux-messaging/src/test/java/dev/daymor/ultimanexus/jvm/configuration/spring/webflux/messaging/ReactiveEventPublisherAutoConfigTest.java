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

import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveEventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging.SpringReactiveEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context-runner tests for {@link ReactiveEventPublisherAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveEventPublisherAutoConfigTest {

    /** The publisher-bean assertion label reused across cases. */
    private static final String PUBLISHER_BEAN = "reactive event publisher bean";

    /** Runner over the auto-configuration. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(ReactiveEventPublisherAutoConfig.class));

    @Test
    void shouldRegisterDefaultReactivePublisherWhenNonePresent() {

        runner.run(context -> {

            assertThat(context).as(PUBLISHER_BEAN).hasSingleBean(ReactiveEventPublisherPort.class);
            assertThat(context.getBean(ReactiveEventPublisherPort.class)).as("default in-process publisher")
                .isInstanceOf(SpringReactiveEventPublisher.class);
        });
    }

    @Test
    void shouldBackOffWhenApplicationSuppliesItsOwnPublisher() {

        runner.withUserConfiguration(CustomPublisherConfig.class).run(context -> {

            assertThat(context).as(PUBLISHER_BEAN).hasSingleBean(ReactiveEventPublisherPort.class);
            assertThat(context.getBean(ReactiveEventPublisherPort.class)).as("application publisher wins")
                .isInstanceOf(CustomReactivePublisher.class);
        });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomPublisherConfig {

        @Bean
        ReactiveEventPublisherPort customReactivePublisher() {

            return new CustomReactivePublisher();
        }
    }

    private static final class CustomReactivePublisher implements ReactiveEventPublisherPort {

        @Override
        public <E> Flow.Publisher<Void> publish(final EntityEvent<E> event) {

            throw new UnsupportedOperationException("test stub");
        }
    }
}
