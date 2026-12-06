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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.event.TrackingPingCreatedEvent;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional coverage of the store-keeping domain-event publish on the
 * {@link TrackingPing} surface.
 *
 * <p>
 * {@code TrackingPing} carries {@code @PersistJpa} <em>and</em>
 * {@code @ExposeMessaging(direction = "OUTBOUND")}, so a REST {@code POST
 * /tracking-pings} persists the entity through its JPA store and the generated
 * {@code TrackingPingService} publishes a {@code TrackingPingCreatedEvent} through the
 * vendor-neutral {@code EventPublisherPort} in the same write transaction. The
 * test posts a trackingPing, captures the outbound event, and reads the persisted row
 * back — proving the store is kept and the event publish ran around the
 * persisted write.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, TrackingPingMessagingEnrichFT.CapturingConfig.class,
    AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class TrackingPingMessagingEnrichFT {

    /** HTTP base path for the generated controller. */
    private static final String TRACKING_PINGS_PATH = "/api/tracking-pings";

    /** Request body posting a single trackingPing by its reading. */
    private static final String REQUEST_BODY = "{\"reading\":\"72\"}";

    /** The reading value the test asserts on. */
    private static final String READING = "72";

    /** Maximum wait for the publishing weave to fire. */
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    /** The REST client driving the writes and reads. */
    @Autowired
    private RestTestClient client;

    /** The recorder capturing the outbound created event. */
    @Autowired
    private CreatedEventRecorder recorder;

    @Test
    void shouldPersistAndPublishWhenPosted() {

        final String location = client.post()
            .uri(TRACKING_PINGS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation()
            .toString();
        final String id = location.substring(location.lastIndexOf('/') + 1);

        await().atMost(TIMEOUT)
            .untilAsserted(
                () -> assertThat(recorder.readings()).as("outbound created-event readings").contains(READING));

        client.get()
            .uri(TRACKING_PINGS_PATH + "/" + id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.reading")
            .isEqualTo(READING);
    }

    /** Test configuration registering the outbound-event recorder. */
    @TestConfiguration(proxyBeanMethods = false)
    static class CapturingConfig {

        /**
         * Registers the recorder that captures the outbound created event the
         * store-keeping weave publishes.
         *
         * @return the created-event recorder.
         */
        @Bean
        CreatedEventRecorder createdEventRecorder() {

            return new CreatedEventRecorder();
        }
    }

    /** Records every outbound {@link TrackingPingCreatedEvent} the weave publishes. */
    static final class CreatedEventRecorder {

        /** The readings carried by every captured event's persisted trackingPing. */
        private final List<String> recordedReadings = new CopyOnWriteArrayList<>();

        /**
         * Captures an outbound created event.
         *
         * @param event the published created event.
         */
        @EventListener
        void onCreated(final TrackingPingCreatedEvent event) {

            recordedReadings.add(event.entity().getReading());
        }

        List<String> readings() {

            return List.copyOf(recordedReadings);
        }
    }
}
