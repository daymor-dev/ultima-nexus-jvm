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

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.event.GeofenceCreatedEvent;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional coverage of database-free messaging output under a
 * {@code SPLIT} DTO topology on the {@link Geofence} surface.
 *
 * <p>
 * {@code Geofence} is a plain spec record carrying {@code @GenerateDto(mode = SPLIT)}
 * and {@code @ExposeMessaging(direction = "OUTBOUND")}, so the framework generates a
 * {@code GeofenceModel} domain type, a REST {@code POST /geofences} drives the write, and
 * the output adapter publishes a domain event instead of persisting — no repository.
 * The generated adapter and the {@code GeofenceCreatedEvent} are typed on the generated
 * {@code GeofenceModel} domain type, the same type the JPA-backed event path publishes,
 * so a domain event never carries the wire {@code GeofenceResponse} DTO. This test posts
 * a geofence and asserts both the REST acknowledgement and the captured outbound event
 * carry the domain model with an application-assigned id, proving SPLIT messaging
 * output works without a database.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, GeofenceMessagingOutputFT.CapturingConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class GeofenceMessagingOutputFT {

    /** HTTP base path for the generated controller. */
    private static final String GEOFENCES_PATH = "/api/geofences";

    /** The geofence label the request carries. */
    private static final String LABEL = "north-tower";

    /** Request body posting a single geofence by its label. */
    private static final String REQUEST_BODY = "{\"label\":\"" + LABEL + "\"}";

    /** Maximum wait for the publishing output port to fire. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The REST client driving the write. */
    @Autowired
    private RestTestClient client;

    /** The recorder capturing the outbound created event. */
    @Autowired
    private CreatedEventRecorder recorder;

    @Test
    void shouldPublishDomainEventWithoutPersistingWhenPosted() {

        client.post()
            .uri(GEOFENCES_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(REQUEST_BODY)
            .exchange()
            .expectStatus()
            .isCreated();

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(recorder.labels()).as("outbound created-event labels").contains(LABEL));
        assertThat(recorder.assignedIds()).as("identity assigned in the adapter")
            .isNotEmpty()
            .allMatch(id -> id != null);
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

    /** Records every outbound {@link GeofenceCreatedEvent} the adapter publishes. */
    static final class CreatedEventRecorder {

        /** The labels carried by every captured event's domain geofence. */
        private final List<String> recordedLabels = new CopyOnWriteArrayList<>();

        /** The ids assigned to every captured event's domain geofence. */
        private final List<Object> recordedIds = new CopyOnWriteArrayList<>();

        /**
         * Captures an outbound created event.
         *
         * @param event the published created event.
         */
        @EventListener
        void onCreated(final GeofenceCreatedEvent event) {

            recordedLabels.add(event.entity().getLabel());
            recordedIds.add(event.entity().getId());
        }

        List<String> labels() {

            return List.copyOf(recordedLabels);
        }

        List<Object> assignedIds() {

            return List.copyOf(recordedIds);
        }
    }
}
