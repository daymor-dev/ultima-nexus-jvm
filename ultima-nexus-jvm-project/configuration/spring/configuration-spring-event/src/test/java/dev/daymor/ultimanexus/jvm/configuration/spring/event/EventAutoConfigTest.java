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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.event.SpringEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the event auto-config registers the
 * in-process publisher by default, binds the backend property, and
 * backs off when the application supplies its own publisher.
 *
 * @author Malcolm Rozé
 */
class EventAutoConfigTest {

    /** Boot-context runner pre-loaded with the event auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventAutoConfig.class));

    @Test
    void shouldRegisterInProcessPublisherByDefault() {

        runner.run(
            context -> assertThat(context.getBean(EventPublisherPort.class)).isInstanceOf(SpringEventPublisher.class));
    }

    @Test
    void shouldBindDefaultBackendWhenUnset() {

        runner.run(context -> assertThat(context.getBean(EventProperties.class).backend())
            .isEqualTo(EventProperties.Backend.SPRING));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPublisher() {

        runner.withUserConfiguration(CustomPublisherConfig.class)
            .run(context -> assertThat(context).hasSingleBean(EventPublisherPort.class).hasBean("customPublisher"));
    }

    @Configuration
    static class CustomPublisherConfig {

        @Bean
        EventPublisherPort customPublisher() {

            return new NoOpPublisher();
        }
    }

    private static final class NoOpPublisher implements EventPublisherPort {

        @Override
        public <E> void publish(final EntityEvent<E> event) {

            // no-op test stub
        }
    }
}
