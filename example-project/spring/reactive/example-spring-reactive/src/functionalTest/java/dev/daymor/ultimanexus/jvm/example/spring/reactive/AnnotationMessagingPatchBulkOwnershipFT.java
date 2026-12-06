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
 * Proves {@code @OwnedBy} holds for the reactive patch and bulk messages: the principal the functions act as patches,
 * files, replaces and deletes only the annotations it owns.
 *
 * <p>
 * A message carries no signed-in user and nothing ambient survives Reactor, so the owner comes from the configured
 * messaging principal, resolved into the scope the dispatchers hand to the scope-taking ports. Each refused message
 * follows an admitted one of the same kind that the test waits for first, so the quiet period that follows a refusal
 * cannot elapse before the function has processed anything. The bulk delivery is atomic: a batch holding an
 * annotation the principal does not own writes nothing, which
 * {@link #shouldRefuseWholeBatchWhenItHoldsSomebodyElsesAnnotation()}
 * proves directly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    properties = "ultima-nexus.messaging.functions="
        + "annotationPatch,annotationSaveAll,annotationUpdateAll,annotationDeleteAll")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class AnnotationMessagingPatchBulkOwnershipFT {

    /** The generated patch function's binding, which the test binder also uses as its destination. */
    private static final String PATCH = "annotationPatch-in-0";

    /** The generated bulk save function's binding. */
    private static final String SAVE_ALL = "annotationSaveAll-in-0";

    /** The generated bulk update function's binding. */
    private static final String UPDATE_ALL = "annotationUpdateAll-in-0";

    /** The generated bulk delete function's binding. */
    private static final String DELETE_ALL = "annotationDeleteAll-in-0";

    /** The subject the functions act as, as configured in {@code application.properties}. */
    private static final String IMPORTER = "courier-importer";

    /** A subject the functions do not act as. */
    private static final String SOMEBODY_ELSE = "courier-somebody-else";

    /** The note a seeded annotation carries. */
    private static final String NOTE = "Left with neighbour";

    /** The note a patch or update writes. */
    private static final String CHANGED_NOTE = "Redelivery arranged";

    /** The entity type an annotation message names. */
    private static final String ENTITY_TYPE = "Annotation";

    /** The room a message body needs, so the builder never grows. */
    private static final int JSON_CAPACITY = 96;

    /** Maximum wait for a function to write. */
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
    void shouldPatchOnlyThePrincipalsOwnAnnotation() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        send(EventType.UPDATED, mine.toString(), body(null, CHANGED_NOTE), PATCH);
        send(EventType.UPDATED, theirs.toString(), body(null, CHANGED_NOTE), PATCH);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).containsExactly(CHANGED_NOTE));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    @Test
    void shouldPatchOneColumnWithoutRestatingTheRequiredOnes() {

        final UUID mine = seed(IMPORTER);

        send(EventType.UPDATED, mine.toString(), "{\"published\":true}", PATCH);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(publishedOf(mine)).containsExactly(true));
        assertThat(noteOf(mine)).containsExactly(NOTE);
    }

    @Test
    void shouldFileEveryItemOfBatchAsThePrincipalsOwn() {

        send(EventType.CREATED, "", array(body(null, NOTE), body(null, CHANGED_NOTE)), SAVE_ALL);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(owners()).containsExactly(IMPORTER, IMPORTER));
    }

    @Test
    void shouldRefuseWholeBatchWhenItHoldsSomebodyElsesAnnotation() {

        send(EventType.CREATED, "", array(body(null, NOTE), body(SOMEBODY_ELSE, NOTE)), SAVE_ALL);
        send(EventType.CREATED, "", array(body(null, CHANGED_NOTE)), SAVE_ALL);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOfAll()).containsExactly(CHANGED_NOTE));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOfAll()).containsExactly(CHANGED_NOTE));
    }

    @Test
    void shouldUpdateBatchOnlyForThePrincipalsOwnAnnotations() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        send(EventType.UPDATED, "", array(bodyOf(mine, CHANGED_NOTE)), UPDATE_ALL);
        send(EventType.UPDATED, "", array(bodyOf(theirs, CHANGED_NOTE)), UPDATE_ALL);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).containsExactly(CHANGED_NOTE));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    @Test
    void shouldDeleteBatchOnlyForThePrincipalsOwnAnnotations() {

        final UUID mine = seed(IMPORTER);
        final UUID theirs = seed(SOMEBODY_ELSE);

        send(EventType.DELETED, "", array('"' + mine.toString() + '"'), DELETE_ALL);
        send(EventType.DELETED, "", array('"' + theirs.toString() + '"'), DELETE_ALL);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(noteOf(mine)).isEmpty());
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(noteOf(theirs)).containsExactly(NOTE));
    }

    private void send(final EventType type, final String id, final String body, final String destination) {

        input.send(MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now())).build(),
            destination);
    }

    private static String array(final String... items) {

        return '[' + String.join(",", items) + ']';
    }

    private static String bodyOf(final UUID id, final String note) {

        return new StringBuilder(JSON_CAPACITY).append("{\"id\":\"")
            .append(id)
            .append("\",\"note\":\"")
            .append(note)
            .append("\"}")
            .toString();
    }

    private static String body(final String owner, final String note) {

        final StringBuilder json = new StringBuilder(JSON_CAPACITY).append("{\"note\":\"").append(note).append('"');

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

    private List<Boolean> publishedOf(final UUID id) {

        return databaseClient.sql("SELECT COALESCE(published, false) FROM annotation WHERE id = :id")
            .bind("id", id)
            .mapValue(Boolean.class)
            .all()
            .collectList()
            .block();
    }
}
