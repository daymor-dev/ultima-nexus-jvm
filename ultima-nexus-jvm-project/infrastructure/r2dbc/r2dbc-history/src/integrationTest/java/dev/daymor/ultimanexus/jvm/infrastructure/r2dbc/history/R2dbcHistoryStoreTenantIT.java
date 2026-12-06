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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryOptions;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link R2dbcHistoryStore} reads a trail within its tenant only, against a live PostgreSQL.
 *
 * <p>
 * A trail recorded under a tenant belongs to that tenant. A read naming no tenant, which a request reaches when no
 * tenant is bound, must find only the trails recorded without a tenant, never another tenant's.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcHistoryStoreTenantIT {

    /** The audited entity type. */
    private static final String MEMO = "Memo";

    /** The tenant owning the recorded trail. */
    private static final String ACME = "acme";

    /** The page every read asks for. */
    private static final PageRequest FIRST_PAGE = PageRequest.ofPage(1, 10, true);

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The reactive connection factory over the live container. */
    private static ConnectionFactory connectionFactory;

    /** The store under test. */
    private R2dbcHistoryStore store;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        connectionFactory = ConnectionFactories.get(ConnectionFactoryOptions.builder()
            .option(ConnectionFactoryOptions.DRIVER, "postgresql")
            .option(ConnectionFactoryOptions.HOST, POSTGRES.getHost())
            .option(ConnectionFactoryOptions.PORT, POSTGRES.getFirstMappedPort())
            .option(ConnectionFactoryOptions.DATABASE, POSTGRES.getDatabaseName())
            .option(ConnectionFactoryOptions.USER, POSTGRES.getUsername())
            .option(ConnectionFactoryOptions.PASSWORD, POSTGRES.getPassword())
            .build());
        new ReactiveHistorySchemaInitializer(connectionFactory).afterSingletonsInstantiated();
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        final DatabaseClient client = DatabaseClient.create(connectionFactory);
        client.sql("DELETE FROM entity_history").then().block();
        store = new R2dbcHistoryStore(client, new EmptyStateCodec());
    }

    @Test
    void shouldNotReadAnotherTenantsTrailWhenTheReadNamesNoTenant() {

        // Arrange
        final String id = recordedFor(ACME);

        // Act
        final Page<HistoryRecord> trail = read(query(id, null));
        final @Nullable HistoryRecord revision
            = ReactorFlow.toMono(store.findRevision(HistoryQuery.ofRevision(ref(id, null), 1))).block();

        // Assert
        assertThat(trail.content()).isEmpty();
        assertThat(trail.totalElements()).isZero();
        assertThat(revision).isNull();
    }

    @Test
    void shouldReadTheTrailOfItsOwnTenant() {

        // Arrange
        final String id = recordedFor(ACME);

        // Act
        final List<HistoryRecord> trail = read(query(id, ACME)).content();

        // Assert
        assertThat(trail).singleElement().extracting(record -> record.ref().tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldReadTrailRecordedWithoutTenantWhenTheReadNamesNone() {

        // Arrange
        final String id = recordedFor(null);

        // Act
        final List<HistoryRecord> trail = read(query(id, null)).content();

        // Assert
        assertThat(trail).hasSize(1);
    }

    private Page<HistoryRecord> read(final HistoryQuery query) {

        return Objects.requireNonNull(ReactorFlow.toMono(store.findRevisions(query, FIRST_PAGE)).block());
    }

    private String recordedFor(final @Nullable String tenant) {

        final String id = UUID.randomUUID().toString();
        ReactorFlow
            .toMono(store
                .append(new HistoryRecord(ref(id, tenant), 1, EventType.CREATED, "alice", Instant.now(), Map.of())))
            .block();
        return id;
    }

    private static HistoryQuery query(final String id, final @Nullable String tenant) {

        return HistoryQuery.of(ref(id, tenant));
    }

    private static AuditedRef ref(final String id, final @Nullable String tenant) {

        return new AuditedRef(MEMO, id, tenant);
    }

    /** Records and reads every state as an empty document. */
    private static final class EmptyStateCodec implements HistoryStateCodec {

        @Override
        public String encode(final Map<String, @Nullable Object> state) {

            return "{}";
        }

        @Override
        public Map<String, @Nullable Object> decode(final String document) {

            return Map.of();
        }
    }
}
