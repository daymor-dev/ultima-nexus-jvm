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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link SpringEventPublisher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringEventPublisherTest {

    /** The Spring publisher the port forwards to. */
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Test
    void shouldForwardEventToApplicationEventPublisherWhenPublished() {

        final SpringEventPublisher publisher = new SpringEventPublisher(applicationEventPublisher);
        final SampleEvent event = new SampleEvent("company-a");

        publisher.publish(event);

        then(applicationEventPublisher).should().publishEvent(event);
    }

    private record SampleEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
