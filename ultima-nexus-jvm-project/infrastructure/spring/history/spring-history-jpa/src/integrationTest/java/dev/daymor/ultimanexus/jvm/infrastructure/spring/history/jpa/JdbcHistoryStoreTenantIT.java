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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history.jpa;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStateCodec;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving {@link JdbcHistoryStore} reads a trail within its tenant only, against a live PostgreSQL.
 *
 * <p>
 * A trail recorded under a tenant belongs to that tenant. A read naming no tenant, which a request reaches when no
 * tenant is bound, must find only the trails recorded without a tenant, never another tenant's.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcHistoryStoreTenantIT {

    /** The audited entity type. */
    private static final String MEMO = "Memo";

    /** The tenant owning the recorded trail. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** PostgreSQL container shared across the test methods. */
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** The template the store runs on. */
    private static JdbcTemplate jdbcTemplate;

    /** The store under test. */
    private JdbcHistoryStore store;

    @BeforeAll
    static void startDatabase() {

        POSTGRES.start();
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        jdbcTemplate = new JdbcTemplate(dataSource);
        new HistorySchemaInitializer(dataSource).afterSingletonsInstantiated();
    }

    @AfterAll
    static void stopDatabase() {

        POSTGRES.stop();
    }

    @BeforeEach
    void setUp() {

        jdbcTemplate.update("DELETE FROM entity_history");
        store = new JdbcHistoryStore(jdbcTemplate, new EmptyStateCodec());
    }

    @Test
    void shouldNotReadAnotherTenantsTrailWhenTheReadNamesNoTenant() {

        // Arrange
        final String id = recordedFor(ACME);

        // Act
        final Page<HistoryRecord> trail = store.findRevisions(query(id, null), PageRequest.ofPage(1, 10, true));
        final Optional<HistoryRecord> revision = store.findRevision(HistoryQuery.ofRevision(ref(id, null), 1));

        // Assert
        assertThat(trail.content()).isEmpty();
        assertThat(trail.totalElements()).isZero();
        assertThat(revision).isEmpty();
    }

    @Test
    void shouldNotReadAnotherTenantsTrailWhenTheReadNamesAnotherTenant() {

        // Arrange
        final String id = recordedFor(ACME);

        // Act
        final Page<HistoryRecord> trail = store.findRevisions(query(id, GLOBEX), PageRequest.ofPage(1, 10, true));

        // Assert
        assertThat(trail.content()).isEmpty();
    }

    @Test
    void shouldReadTheTrailOfItsOwnTenant() {

        // Arrange
        final String id = recordedFor(ACME);

        // Act
        final Page<HistoryRecord> trail = store.findRevisions(query(id, ACME), PageRequest.ofPage(1, 10, true));

        // Assert
        assertThat(trail.content()).singleElement().extracting(record -> record.ref().tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldReadTrailRecordedWithoutTenantWhenTheReadNamesNone() {

        // Arrange
        final String id = recordedFor(null);

        // Act
        final Page<HistoryRecord> trail = store.findRevisions(query(id, null), PageRequest.ofPage(1, 10, true));

        // Assert
        assertThat(trail.content()).hasSize(1);
    }

    private String recordedFor(final @Nullable String tenant) {

        final String id = UUID.randomUUID().toString();
        store.append(new HistoryRecord(ref(id, tenant), 1, EventType.CREATED, "alice", Instant.now(), Map.of()));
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
