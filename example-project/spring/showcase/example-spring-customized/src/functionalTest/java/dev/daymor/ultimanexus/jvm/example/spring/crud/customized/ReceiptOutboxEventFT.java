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
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Functional coverage of the transactional-outbox event backend on the
 * {@link Receipt} surface.
 *
 * <p>
 * With {@code ultima-nexus.events.backend=outbox}, a write through the
 * generated controller persists the domain event to
 * {@code un_event_outbox} in the same transaction. The scheduled relay
 * then forwards the row to the capturing broker stand-in and marks it
 * processed — proving the persist-then-forward path end to end without
 * a live message broker.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "ultima-nexus.events.backend=outbox", "ultima-nexus.events.outbox.poll-interval=PT0.2S"
})
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, ReceiptOutboxEventFT.OutboxTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class ReceiptOutboxEventFT {

    /** The HTTP base path for the generated receipt controller. */
    private static final String RECEIPTS_PATH = "/api/receipts";

    /** Request-body key for the receipt reference. */
    private static final String REFERENCE_KEY = "reference";

    /** Sample receipt reference. */
    private static final String REFERENCE = "R-001";

    /** HTTP 201 CREATED. */
    private static final int HTTP_CREATED = 201;

    /** Maximum wait for the scheduled relay to drain. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The RestTestClient autowired into every test. */
    @Autowired
    private RestTestClient client;

    /** The capturing broker stand-in the relay forwards to. */
    @Autowired
    private CapturingDelegate delegate;

    @Test
    void shouldPersistEventToOutboxThenRelayForwardsItWhenReceiptCreated() {

        client.post()
            .uri(RECEIPTS_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(REFERENCE_KEY, REFERENCE))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_CREATED);

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(delegate.entityTypes()).as("forwarded entity types").contains("Receipt"));
    }

    /**
     * Test configuration registering the capturing broker stand-in the
     * relay forwards to. The framework provisions the {@code un_event_outbox}
     * table itself when the outbox backend is active, so the test no longer
     * creates it.
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class OutboxTestConfig {

        /**
         * Registers the capturing broker stand-in the relay forwards to.
         *
         * @return the capturing delegate.
         */
        @Bean
        CapturingDelegate capturingDelegate() {

            return new CapturingDelegate();
        }
    }

    /** Broker stand-in recording every message the relay forwards. */
    static final class CapturingDelegate implements EventMessagePublisher {

        /** The entity types of every forwarded message, in order. */
        private final List<String> forwardedTypes = new CopyOnWriteArrayList<>();

        @Override
        public void send(final EventMessage message) {

            forwardedTypes.add(message.entityType());
        }

        List<String> entityTypes() {

            return List.copyOf(forwardedTypes);
        }
    }
}
