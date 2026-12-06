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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.reactive.event.PulseCreatedEvent;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * End-to-end functional test for the reactive, database-free messaging
 * output adapter on the {@link Pulse} surface — a reactive {@code POST}
 * drives a write that is published as a domain event instead of persisted.
 *
 * <p>
 * {@code Pulse} carries {@code @ExposeReactiveRest} and
 * {@code @ExposeReactiveMessaging(direction = "OUTBOUND")}, so the
 * framework generates a reactive WebFlux controller whose write flows
 * through the reactive output adapter, which publishes a
 * {@code PulseCreatedEvent} through the reactive event-publication seam
 * rather than persisting — no repository, no database. This test posts a
 * pulse over the reactive HTTP surface and asserts both the {@code 201}
 * acknowledgement and the captured outbound event carry the model with an
 * application-assigned id, proving reactive messaging output works without
 * a store.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, PulseReactiveMessagingOutputFT.CapturingConfig.class, SecuredFtTestConfig.class
})
class PulseReactiveMessagingOutputFT {

    /** The base path the {@code Pulse} entity is exposed at. */
    private static final String PATH = "/api/pulses";

    /** The path template of a pulse addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The problem-detail member carrying the error code. */
    private static final String TITLE_PATH = "$.title";

    /** The signal the request carries. */
    private static final String SIGNAL = "heartbeat";

    /** An HTTP-date for a conditional header; the store cannot read a row back, so it is never compared. */
    private static final String HTTP_DATE = "Wed, 01 Jul 2026 00:00:00 GMT";

    /** The error code a request with a precondition the store cannot evaluate is answered with. */
    private static final String PRECONDITION_NOT_SUPPORTED = "precondition_not_supported";

    /** Maximum wait for the publishing output port to fire. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Mints the bearer token every request needs: one @Secured entity locks the whole application. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The recorder capturing the outbound created event. */
    @Autowired
    private CreatedEventRecorder recorder;

    /** The reactive HTTP test client bound to the running server. */
    private WebTestClient webTestClient;

    @BeforeEach
    void bindClient() {

        webTestClient = AuthenticatedWebTestClients.boundTo(port, jwtTestFactory);
    }

    @Test
    void shouldPublishDomainEventWithoutPersistingWhenPosted() {

        webTestClient.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new PulseView(null, SIGNAL))
            .exchange()
            .expectStatus()
            .isCreated();

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(recorder.signals()).as("outbound created-event signals").contains(SIGNAL));
        assertThat(recorder.assignedIds()).as("identity assigned in the adapter")
            .isNotEmpty()
            .allMatch(id -> id != null);
    }

    // A conditional request needs the stored row, and a pulse is published rather than stored: the framework
    // answers 501 with a documented code instead of an internal error, and never pretends the precondition held.
    @Test
    void shouldAnswerNotImplementedToPutThatNamesPrecondition() {

        webTestClient.put()
            .uri(BY_ID, UUID.randomUUID())
            .header(HttpHeaders.IF_UNMODIFIED_SINCE, HTTP_DATE)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(new PulseView(null, SIGNAL))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_IMPLEMENTED)
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(PRECONDITION_NOT_SUPPORTED)
            .jsonPath("$.detail")
            .value(detail -> assertThat(String.valueOf(detail)).contains("If-Unmodified-Since")
                .doesNotContain("Exception"));
    }

    @Test
    void shouldAnswerNotImplementedToDeleteThatNamesPrecondition() {

        webTestClient.delete()
            .uri(BY_ID, UUID.randomUUID())
            .header(HttpHeaders.IF_MATCH, "\"1\"")
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.NOT_IMPLEMENTED)
            .expectBody()
            .jsonPath(TITLE_PATH)
            .isEqualTo(PRECONDITION_NOT_SUPPORTED);
    }

    /** Test configuration registering the outbound-event recorder. */
    @TestConfiguration(proxyBeanMethods = false)
    static class CapturingConfig {

        /**
         * Registers the recorder that captures the outbound created event
         * the publishing output port emits.
         *
         * @return the created-event recorder.
         */
        @Bean
        CreatedEventRecorder createdEventRecorder() {

            return new CreatedEventRecorder();
        }
    }

    /** Records every outbound {@link PulseCreatedEvent} the adapter publishes. */
    static final class CreatedEventRecorder {

        /** The signals carried by every captured event's domain pulse. */
        private final List<String> recordedSignals = new CopyOnWriteArrayList<>();

        /** The ids assigned to every captured event's domain pulse. */
        private final List<Object> recordedIds = new CopyOnWriteArrayList<>();

        /**
         * Captures an outbound created event.
         *
         * @param event the published created event.
         */
        @EventListener
        void onCreated(final PulseCreatedEvent event) {

            recordedSignals.add(event.entity().getSignal());
            recordedIds.add(event.entity().getId());
        }

        List<String> signals() {

            return List.copyOf(recordedSignals);
        }

        List<Object> assignedIds() {

            return List.copyOf(recordedIds);
        }
    }

    /**
     * Minimal view of a {@code Pulse} request body for serialization in the
     * test client.
     *
     * @param id     The pulse id (absent on create requests).
     * @param signal The signal name.
     */
    private record PulseView(@Nullable UUID id, @Nullable String signal) {}
}
