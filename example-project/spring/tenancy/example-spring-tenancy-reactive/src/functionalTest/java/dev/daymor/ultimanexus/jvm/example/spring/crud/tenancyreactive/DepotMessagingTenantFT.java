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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.stream.binder.test.InputDestination;
import org.springframework.cloud.stream.binder.test.TestChannelBinderConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Proves the reactive broker consumers of a {@code @TenantScoped} entity run every command under the tenant the
 * message names.
 *
 * <p>
 * A message carries its tenant beside its payload, and the consumer writes it into the Reactor context of the command
 * it runs, so the statements of the command, which hop threads, state it. A save stores the row under the message's
 * tenant, a delete of a row another tenant holds changes nothing, and a message naming no tenant is refused by the
 * store. A refused message follows an admitted one that the test waits for first, so the quiet period that follows a
 * refusal cannot elapse before the consumer has processed anything.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(properties = {
    ReactiveStack.WEB_APPLICATION_TYPE, "ultima-nexus.messaging.functions=depotSave,depotDelete,depotRestore"
})
@Import({
    PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
class DepotMessagingTenantFT {

    /** Why a row carries the tenant of its message. */
    private static final String STORED_UNDER_TENANT = "stored under the message's tenant";

    /** The parameter binding a depot's code. */
    private static final String CODE = "code";

    /** The generated save consumer's binding, which the test binder also uses as its destination. */
    private static final String SAVE = "depotSave-in-0";

    /** The generated delete consumer's binding. */
    private static final String DELETE = "depotDelete-in-0";

    /** The generated restore consumer's binding. */
    private static final String RESTORE = "depotRestore-in-0";

    /** The entity type a depot message names. */
    private static final String ENTITY_TYPE = "Depot";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** Maximum wait for a consumer to write. */
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    /** How long a refused message is watched for a change that must never appear. */
    private static final Duration QUIET_PERIOD = Duration.ofSeconds(3);

    /** The test binder's input. */
    @Autowired
    private InputDestination input;

    /** The reactive client the outcome is read from. */
    @Autowired
    private DatabaseClient database;

    @BeforeEach
    void clearDepots() {

        database.sql("DELETE FROM depot").fetch().rowsUpdated().block();
    }

    @Test
    void shouldStoreTheSavedDepotUnderTheTenantTheMessageNames() {

        send(EventType.CREATED, "", "{\"code\":\"M-ACME\",\"capacity\":3}", SAVE, ACME);
        send(EventType.CREATED, "", "{\"code\":\"M-GLOBEX\",\"capacity\":4}", SAVE, GLOBEX);

        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(tenantOf("M-ACME")).as(STORED_UNDER_TENANT).isEqualTo(ACME));
        await().atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(tenantOf("M-GLOBEX")).as(STORED_UNDER_TENANT).isEqualTo(GLOBEX));
    }

    @Test
    void shouldDeleteAndRestoreOnlyTheTenantsOwnDepot() {

        final UUID mine = seed(ACME, "D-MINE");
        final UUID theirs = seed(GLOBEX, "D-THEIRS");

        send(EventType.DELETED, theirs.toString(), "", DELETE, ACME);
        send(EventType.DELETED, mine.toString(), "", DELETE, ACME);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).isTrue());
        await().during(QUIET_PERIOD)
            .atMost(TIMEOUT)
            .untilAsserted(() -> assertThat(deleted(theirs)).as("the other tenant's row stays visible").isFalse());

        send(EventType.UPDATED, mine.toString(), "", RESTORE, GLOBEX);
        send(EventType.UPDATED, mine.toString(), "", RESTORE, ACME);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(deleted(mine)).isFalse());
    }

    @Test
    void shouldRefuseTheMessageNamingNoTenant() {

        final UUID mine = seed(ACME, "D-KEEP");

        send(EventType.DELETED, mine.toString(), "", DELETE, null);
        send(EventType.DELETED, mine.toString(), "", DELETE, " ");
        send(EventType.CREATED, "", "{\"code\":\"M-NOBODY\",\"capacity\":1}", SAVE, null);
        send(EventType.CREATED, "", "{\"code\":\"M-LAST\",\"capacity\":2}", SAVE, ACME);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(tenantOf("M-LAST")).isEqualTo(ACME));
        assertThat(deleted(mine)).as("a message naming no tenant reaches no tenant's row").isFalse();
        assertThat(tenantOf("M-NOBODY")).as("a message naming no tenant stores nothing").isNull();
    }

    private void send(
        final EventType type, final String id, final String body, final String destination,
        final @Nullable String tenant) {

        input.send(
            MessageBuilder.withPayload(new EventMessage(type, ENTITY_TYPE, id, body, Instant.now(), tenant)).build(),
            destination);
    }

    private UUID seed(final String tenant, final String code) {

        final UUID id = UUID.randomUUID();

        database
            .sql("INSERT INTO depot (id, code, capacity, deleted, tenant_id) "
                + "VALUES (:id, :code, 1, FALSE, :tenant)")
            .bind("id", id)
            .bind(CODE, code)
            .bind("tenant", tenant)
            .fetch()
            .rowsUpdated()
            .block();
        return id;
    }

    private @Nullable String tenantOf(final String code) {

        return database.sql("SELECT tenant_id FROM depot WHERE code = :code")
            .bind(CODE, code)
            .mapValue(String.class)
            .one()
            .block();
    }

    private boolean deleted(final UUID id) {

        return Boolean.TRUE.equals(database.sql("SELECT deleted FROM depot WHERE id = :id")
            .bind("id", id)
            .mapValue(Boolean.class)
            .one()
            .block());
    }
}
