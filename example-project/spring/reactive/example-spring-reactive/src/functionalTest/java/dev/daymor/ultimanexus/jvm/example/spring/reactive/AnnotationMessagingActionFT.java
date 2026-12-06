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
 * Proves {@code @OwnedBy} holds for a business action driven by a reactive broker message: the action acts as the
 * configured messaging principal, so it rewrites that principal's own annotation and never somebody else's.
 *
 * <p>
 * The action's use case reads the ownership scope from the Reactor context of its own subscription; the dispatcher
 * writes the principal there, so a row the principal does not own answers as one that does not exist and the method
 * never runs for it. The refused message is logged and skipped, and the message after it is still consumed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=annotationAmend")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class AnnotationMessagingActionFT {

    /** The generated action function's binding, which the test binder also uses as its destination. */
    private static final String AMEND_BINDING = "annotationAmend-in-0";

    /** The subject the consumers act as, as configured in {@code application.properties}. */
    private static final String IMPORTER = "courier-importer";

    /** A subject the consumers do not act as. */
    private static final String SOMEBODY_ELSE = "courier-somebody-else";

    /** The note a seeded annotation carries. */
    private static final String NOTE = "Left with neighbour";

    /** The note the action writes. */
    private static final String AMENDED_NOTE = "Redelivery arranged";

    /** Maximum wait for the consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** How long a refused message is watched for a change that must never appear. */
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(3);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The reactive client the outcome is read from. */
    @Autowired
    private DatabaseClient databaseClient;

    @BeforeEach
    void clearAnnotations() {

        databaseClient.sql("DELETE FROM annotation").fetch().rowsUpdated().block();
    }

    @Test
    void shouldAmendTheConsumersOwnAnnotation() {

        final UUID mine = seed(IMPORTER);

        amend(mine);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).containsExactly(AMENDED_NOTE));
    }

    @Test
    void shouldNotAmendAnnotationOwnedBySomebodyElse() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        amend(theirs);
        amend(mine);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).containsExactly(AMENDED_NOTE));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    private void amend(final UUID id) {

        final String body = "{\"id\":\"" + id + "\",\"newNote\":\"" + AMENDED_NOTE + "\"}";
        input.send(MessageBuilder
            .withPayload(new EventMessage(EventType.UPDATED, "Annotation", id.toString(), body, Instant.now()))
            .build(), AMEND_BINDING);
    }

    private UUID seed(final String owner) {

        final UUID id = UUID.randomUUID();

        databaseClient.sql("INSERT INTO annotation (id, note, owner) VALUES (:id, :note, :owner)")
            .bind("id", id)
            .bind("note", NOTE)
            .bind("owner", owner)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private List<String> noteOf(final UUID id) {

        return databaseClient.sql("SELECT note FROM annotation WHERE id = :id")
            .bind("id", id)
            .mapValue(String.class)
            .all()
            .collectList()
            .block();
    }
}
