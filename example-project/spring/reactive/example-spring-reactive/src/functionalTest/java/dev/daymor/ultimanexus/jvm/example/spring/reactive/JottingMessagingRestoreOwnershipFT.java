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
 * Proves the broker restore of an owned, soft-deleting entity holds the owner scope: the principal the consumers act
 * as brings back its own deleted jottings and none another courier owns.
 *
 * <p>
 * A message carries no signed-in user and nothing ambient survives Reactor, so the owner comes from the configured
 * messaging principal, resolved into the scope the reactive restore port takes. The refused restore follows an
 * admitted one that the test waits for first, so the quiet period that follows a refusal cannot elapse before the
 * consumer has processed anything.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=jottingSave,jottingDelete,jottingRestore")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class JottingMessagingRestoreOwnershipFT {

    /** The generated delete consumer's binding, which the test binder also uses as its destination. */
    private static final String DELETE = "jottingDelete-in-0";

    /** The generated restore consumer's binding. */
    private static final String RESTORE = "jottingRestore-in-0";

    /** The subject the consumers act as, as configured in {@code application.properties}. */
    private static final String IMPORTER = "courier-importer";

    /** A subject the consumers do not act as. */
    private static final String SOMEBODY_ELSE = "courier-somebody-else";

    /** The entity type a jotting message names. */
    private static final String ENTITY_TYPE = "Jotting";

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
    void clearJottings() {

        databaseClient.sql("DELETE FROM jotting").fetch().rowsUpdated().block();
    }

    @Test
    void shouldRestoreOnlyTheConsumersOwnDeletedJotting() {

        final UUID mine = seedDeleted(IMPORTER);
        final UUID theirs = seedDeleted(SOMEBODY_ELSE);

        send(theirs, RESTORE);
        send(mine, RESTORE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).containsExactly(false));
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(
                () -> assertThat(deleted(theirs)).as("the other courier's row stays deleted").containsExactly(true));
    }

    @Test
    void shouldDeleteThenRestoreTheConsumersOwnJotting() {

        final UUID mine = seed(IMPORTER);

        send(mine, DELETE);
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).containsExactly(true));

        send(mine, RESTORE);
        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).containsExactly(false));
    }

    @Test
    void shouldKeepConsumingAfterRestoringUnknownJotting() {

        final UUID mine = seedDeleted(IMPORTER);

        send(UUID.randomUUID(), RESTORE);
        send(mine, RESTORE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).containsExactly(false));
    }

    private void send(final UUID id, final String destination) {

        input.send(MessageBuilder
            .withPayload(new EventMessage(EventType.CREATED, ENTITY_TYPE, id.toString(), "", Instant.now()))
            .build(), destination);
    }

    private UUID seed(final String owner) {

        return insert(owner, false);
    }

    private UUID seedDeleted(final String owner) {

        return insert(owner, true);
    }

    private UUID insert(final String owner, final boolean deleted) {

        final UUID id = UUID.randomUUID();

        databaseClient.sql("INSERT INTO jotting (id, body, owner, deleted) VALUES (:id, :body, :owner, :deleted)")
            .bind("id", id)
            .bind("body", "Gate code changed")
            .bind("owner", owner)
            .bind("deleted", deleted)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private List<Boolean> deleted(final UUID id) {

        return databaseClient.sql("SELECT deleted FROM jotting WHERE id = :id")
            .bind("id", id)
            .mapValue(Boolean.class)
            .all()
            .collectList()
            .block();
    }
}
