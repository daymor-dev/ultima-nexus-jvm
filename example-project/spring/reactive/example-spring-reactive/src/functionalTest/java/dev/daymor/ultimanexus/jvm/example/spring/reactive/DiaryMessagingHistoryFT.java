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
 * Proves a reactive broker message is written as the configured messaging principal all the way to the audit
 * trail: each revision a save, an update or a delete leaves records that principal as its author.
 *
 * <p>
 * A message carries no signed-in user and nothing ambient survives Reactor, so the principal is written to the
 * Reactor context of the command's own subscription. Without that, the history bridge finds no acting user and
 * the revision is stamped with nobody.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = "ultima-nexus.messaging.functions=diarySave,diaryUpdate,diaryDelete")
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
class DiaryMessagingHistoryFT {

    /** The generated save consumer's binding. */
    private static final String SAVE = "diarySave-in-0";

    /** The generated update consumer's binding. */
    private static final String UPDATE = "diaryUpdate-in-0";

    /** The generated delete consumer's binding. */
    private static final String DELETE = "diaryDelete-in-0";

    /** The subject the consumers act as, as configured in {@code application.properties}. */
    private static final String IMPORTER = "courier-importer";

    /** The entity type a diary message names. */
    private static final String ENTITY_TYPE = "Diary";

    /** The entry a seeded diary carries. */
    private static final String ENTRY = "Depot opened at six";

    /** The query reading every revision's kind and author, oldest first. */
    private static final String REVISIONS_SQL
        = "SELECT kind || ':' || COALESCE(changed_by, 'nobody') FROM entity_history" + " ORDER BY revision";

    /** Maximum wait for the consumer to write and the trail to fill. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The reactive client the outcome is read from. */
    @Autowired
    private DatabaseClient databaseClient;

    @BeforeEach
    void clearTables() {

        databaseClient.sql("DELETE FROM entity_history").fetch().rowsUpdated().block();
        databaseClient.sql("DELETE FROM diary").fetch().rowsUpdated().block();
    }

    @Test
    void shouldRecordPrincipalAsAuthorOfSavedEntry() {

        send(EventType.CREATED, "", "{\"entry\":\"" + ENTRY + "\"}", SAVE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisions()).containsExactly("CREATED:" + IMPORTER));
    }

    @Test
    void shouldRecordPrincipalAsAuthorOfUpdatedEntry() {

        final UUID id = seed();

        send(EventType.UPDATED, id.toString(), "{\"id\":\"" + id + "\",\"entry\":\"Depot closed\"}", UPDATE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisions()).containsExactly("UPDATED:" + IMPORTER));
    }

    @Test
    void shouldRecordPrincipalAsAuthorOfDeletedEntry() {

        final UUID id = seed();

        send(EventType.DELETED, id.toString(), "", DELETE);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(revisions()).containsExactly("DELETED:" + IMPORTER));
    }

    private void send(final EventType type, final String id, final String body, final String destination) {

        input.send(MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now())).build(),
            destination);
    }

    private UUID seed() {

        final UUID id = UUID.randomUUID();

        databaseClient.sql("INSERT INTO diary (id, entry, owner) VALUES (:id, :entry, :owner)")
            .bind("id", id)
            .bind("entry", ENTRY)
            .bind("owner", IMPORTER)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private List<String> revisions() {

        return databaseClient.sql(REVISIONS_SQL).mapValue(String.class).all().collectList().block();
    }
}
