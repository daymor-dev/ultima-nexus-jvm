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
 * Proves {@code @OwnedBy} holds for reactive broker messages: the principal the consumers act as owns what it
 * files and reaches only the annotations it owns.
 *
 * <p>
 * A message carries no signed-in user and nothing ambient survives Reactor, so the owner comes from the configured
 * messaging principal, resolved into the scope the reactive write ports take. Each refused message follows an
 * admitted one of the same kind that the test waits for first, so the quiet period that follows a refusal cannot
 * elapse before the consumer has processed anything.
 * </p>
 *
 * <p>
 * The cases share one context: a refused message is logged and skipped, and the consumer goes on with the next
 * one, which {@link #shouldKeepConsumingAfterRefusingOneMessage()} proves directly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=annotationSave,annotationUpdate,annotationDelete")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class AnnotationMessagingOwnershipFT {

    /** The generated save consumer's binding, which the test binder also uses as its destination. */
    private static final String SAVE = "annotationSave-in-0";

    /** The generated update consumer's binding. */
    private static final String UPDATE = "annotationUpdate-in-0";

    /** The generated delete consumer's binding. */
    private static final String DELETE = "annotationDelete-in-0";

    /** The subject the consumers act as, as configured in {@code application.properties}. */
    private static final String IMPORTER = "courier-importer";

    /** A subject the consumers do not act as. */
    private static final String SOMEBODY_ELSE = "courier-somebody-else";

    /** The note a seeded annotation carries. */
    private static final String NOTE = "Left with neighbour";

    /** The note an update writes. */
    private static final String UPDATED_NOTE = "Redelivery arranged";

    /** The entity type an annotation message names. */
    private static final String ENTITY_TYPE = "Annotation";

    /** The room a message body needs, so the builder never grows. */
    private static final int JSON_CAPACITY = 96;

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
    void shouldFileOwnerLessAnnotationAsTheConsumersOwn() {

        send(EventType.CREATED, "", body(null, NOTE, null), SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(owners()).containsExactly(IMPORTER));
    }

    @Test
    void shouldRefuseFilingAnnotationOwnedBySomebodyElse() {

        send(EventType.CREATED, "", body(null, NOTE, IMPORTER), SAVE);
        send(EventType.CREATED, "", body(null, NOTE, SOMEBODY_ELSE), SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(owners()).isNotEmpty());
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(owners()).containsExactly(IMPORTER));
    }

    @Test
    void shouldKeepConsumingAfterRefusingOneMessage() {

        send(EventType.CREATED, "", body(null, NOTE, SOMEBODY_ELSE), SAVE);
        send(EventType.CREATED, "", body(null, NOTE, null), SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(owners()).containsExactly(IMPORTER));
    }

    @Test
    void shouldKeepConsumingAfterSkippingAnInvalidMessage() {

        send(EventType.CREATED, "", body(null, " ", null), SAVE);
        send(EventType.CREATED, "", body(null, NOTE, null), SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOfAll()).containsExactly(NOTE));
    }

    @Test
    void shouldUpdateOnlyTheConsumersOwnAnnotation() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        send(EventType.UPDATED, mine.toString(), body(mine, UPDATED_NOTE, null), UPDATE);
        send(EventType.UPDATED, theirs.toString(), body(theirs, UPDATED_NOTE, null), UPDATE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).containsExactly(UPDATED_NOTE));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    @Test
    void shouldDeleteOnlyTheConsumersOwnAnnotation() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        send(EventType.DELETED, mine.toString(), "", DELETE);
        send(EventType.DELETED, theirs.toString(), "", DELETE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).isEmpty());
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    private void send(final EventType type, final String id, final String body, final String destination) {

        input.send(MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now())).build(),
            destination);
    }

    private static String body(final UUID id, final String note, final String owner) {

        final StringBuilder json = new StringBuilder(JSON_CAPACITY).append('{');

        if (id != null) {

            json.append("\"id\":\"").append(id).append("\",");
        }
        json.append("\"note\":\"").append(note).append('"');

        if (owner != null) {

            json.append(",\"owner\":\"").append(owner).append('"');
        }
        return json.append('}').toString();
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

    private List<String> owners() {

        return databaseClient.sql("SELECT owner FROM annotation").mapValue(String.class).all().collectList().block();
    }

    private List<String> noteOfAll() {

        return databaseClient.sql("SELECT note FROM annotation").mapValue(String.class).all().collectList().block();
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
