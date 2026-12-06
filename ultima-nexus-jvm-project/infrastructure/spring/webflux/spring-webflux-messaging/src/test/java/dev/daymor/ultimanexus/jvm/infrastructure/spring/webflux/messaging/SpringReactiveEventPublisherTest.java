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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import reactor.adapter.JdkFlowAdapter;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link SpringReactiveEventPublisher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringReactiveEventPublisherTest {

    /** The sample entity snapshot carried by the test events. */
    private static final String ENTITY = "acme";

    /** The Spring publisher events are forwarded to. */
    @Mock
    private ApplicationEventPublisher delegate;

    @Test
    void shouldForwardEventToDelegateWhenSubscribed() {

        final SpringReactiveEventPublisher publisher = new SpringReactiveEventPublisher(delegate);
        final EntityEvent<String> event = new TestEvent(ENTITY);

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(publisher.publish(event))).verifyComplete();

        then(delegate).should().publishEvent(event);
    }

    @Test
    void shouldNotForwardEventUntilSubscribed() {

        final SpringReactiveEventPublisher publisher = new SpringReactiveEventPublisher(delegate);

        publisher.publish(new TestEvent(ENTITY));

        then(delegate).should(never()).publishEvent(any());
    }

    private record TestEvent(String entity) implements EntityEvent<String> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
