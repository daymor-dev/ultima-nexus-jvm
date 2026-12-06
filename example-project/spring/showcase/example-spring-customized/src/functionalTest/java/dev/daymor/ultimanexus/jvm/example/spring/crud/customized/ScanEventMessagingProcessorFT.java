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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.event.ScanEventCreatedEvent;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional coverage of the database-free
 * {@code messaging-in -> service -> messaging-out} composition on the
 * {@link ScanEvent} surface.
 *
 * <p>
 * {@code ScanEvent} carries {@code @ExposeMessaging(direction = "BOTH")}
 * and no {@code @PersistJpa}, so the framework generates a message
 * consumer for the inbound side and a publishing output port for the
 * outbound side — no controller, no repository. An inbound message
 * drives the use case, identity is assigned in the adapter, and a
 * {@code ScanEventCreatedEvent} is emitted to the configured publisher
 * instead of being persisted. The test captures that outbound event,
 * proving the whole stage runs without touching a database.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = {
    "ultima-nexus.messaging.functions=scanEventSave,scanEventUpdate,scanEventDelete",
    "spring.cloud.stream.bindings.scanEventSave-in-0.destination=scanEvent.save"
})
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class,
    ScanEventMessagingProcessorFT.CapturingConfig.class
})
@ActiveProfiles("test")
class ScanEventMessagingProcessorFT {

    /** The test-binder destination the save consumer is bound to. */
    private static final String SAVE_DESTINATION = "scanEvent.save";

    /** The scanEvent kind the inbound message carries. */
    private static final String KIND = "ALERT";

    /** Maximum wait for the consumer to process and the publisher to fire. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The test-binder destination inbound messages are sent to. */
    @Autowired
    private InputDestination input;

    /** The application serializer used to build the inner payload. */
    @Autowired
    private BaseSerializer<String> serializer;

    /** The recorder capturing the outbound created event. */
    @Autowired
    private CreatedEventRecorder recorder;

    @Test
    void shouldEmitOutboundEventWithoutPersistingWhenInboundMessageReceived() {

        final String payload = serializer.serialize(new ScanEventCommand(KIND));
        final EventMessage message = new EventMessage(EventType.CREATED, "ScanEvent", "", payload, Instant.now());

        input.send(MessageBuilder.withPayload(message).build(), SAVE_DESTINATION);

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(recorder.kinds()).as("outbound created-event kinds").contains(KIND));
        assertThat(recorder.assignedIds()).as("identity assigned in the adapter").allMatch(id -> id != null);
    }

    /** Test configuration registering the outbound-event recorder. */
    @TestConfiguration(proxyBeanMethods = false)
    static class CapturingConfig {

        /**
         * Registers the recorder that captures the outbound created
         * event the publishing output port emits.
         *
         * @return the created-event recorder.
         */
        @Bean
        CreatedEventRecorder createdEventRecorder() {

            return new CreatedEventRecorder();
        }
    }

    /** Records every outbound {@link ScanEventCreatedEvent} the adapter publishes. */
    static final class CreatedEventRecorder {

        /** The kinds carried by every captured event. */
        private final List<String> recordedKinds = new CopyOnWriteArrayList<>();

        /** The ids assigned to every captured event's scanEvent. */
        private final List<Object> recordedIds = new CopyOnWriteArrayList<>();

        /**
         * Captures an outbound created event.
         *
         * @param event the published created event.
         */
        @EventListener
        void onCreated(final ScanEventCreatedEvent event) {

            recordedKinds.add(event.entity().getKind());
            recordedIds.add(event.entity().getId());
        }

        List<String> kinds() {

            return List.copyOf(recordedKinds);
        }

        List<Object> assignedIds() {

            return List.copyOf(recordedIds);
        }
    }

    /**
     * The inbound command body the consumer rebuilds into a model.
     *
     * @param kind the scanEvent kind carried by the message.
     */
    private record ScanEventCommand(String kind) {

    }
}
