/*
 * Copyright (C) 2026 daymor.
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
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves a business action travels over reactive messaging: a broker message drives the action's reactive use case
 * with no HTTP request and no controller.
 *
 * <p>
 * {@code Telemetry} carries {@code rename} (a self-mutation) and {@code open} (a static factory). Each is bound to a
 * generated reactive function, which rebuilds the action's command from the message and subscribes to the use case.
 * A message the use case refuses - here, one naming a row that does not exist - is logged and skipped, and the next
 * message is still consumed, which {@link #shouldKeepConsumingAfterRefusingOneMessage()} proves directly. The
 * self-mutation's own happy path is proven by the generated {@code TelemetryMessagingFT}, so this class keeps what the
 * generator does not drive: the static factory and the refusal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=telemetryRename,telemetryOpen")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class TelemetryReactiveMessagingActionFT {

    /** The generated self-mutation function's binding, which the test binder also uses as its destination. */
    private static final String RENAME_BINDING = "telemetryRename-in-0";

    /** The generated static-factory function's binding. */
    private static final String OPEN = "telemetryOpen-in-0";

    /** The entity type a telemetry message names. */
    private static final String ENTITY_TYPE = "Telemetry";

    /** The metric a seeded row carries. */
    private static final String SEEDED = "cpu.load";

    /** The metric the rename writes. */
    private static final String RENAMED = "cpu.temperature";

    /** The metric the factory records. */
    private static final String OPENED = "disk.usage";

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The reactive client the outcome is read from. */
    @Autowired
    private DatabaseClient databaseClient;

    @BeforeEach
    void clearTelemetry() {

        databaseClient.sql("DELETE FROM telemetry").fetch().rowsUpdated().block();
    }

    @Test
    void shouldCreateRowWhenFactoryActionMessageReceived() {

        send(EventType.CREATED, "", "{\"name\":\"" + OPENED + "\"}", OPEN);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(metrics()).containsExactly(OPENED));
    }

    @Test
    void shouldKeepConsumingAfterRefusingOneMessage() {

        final UUID id = seed();
        final UUID missing = UUID.randomUUID();

        rename(missing);
        rename(id);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(metrics()).containsExactly(RENAMED));
    }

    private void rename(final UUID id) {

        final String body = "{\"id\":\"" + id + "\",\"newMetric\":\"" + RENAMED + "\"}";
        send(EventType.UPDATED, id.toString(), body, RENAME_BINDING);
    }

    private void send(final EventType type, final String id, final String body, final String destination) {

        input.send(MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now())).build(),
            destination);
    }

    private UUID seed() {

        final UUID id = UUID.randomUUID();

        databaseClient.sql("INSERT INTO telemetry (id, metric) VALUES (:id, :metric)")
            .bind("id", id)
            .bind("metric", SEEDED)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private List<String> metrics() {

        return databaseClient.sql("SELECT metric FROM telemetry").mapValue(String.class).all().collectList().block();
    }
}
