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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test for the predicate-driven
 * {@code DELETE_FILTERED} surface on {@link AuditLog} — a flat,
 * scalars-only entity whose generated table has no side tables, so
 * a filtered delete compiles to one {@code DELETE … WHERE …}
 * statement rather than the cascade-safe load-then-delete fallback
 * an entity with collection tables needs.
 *
 * <p>
 * The single-statement assertion is the point: {@code AuditLog}
 * carries {@code @Bulk(operations = {SAVE_ALL, DELETE_FILTERED})}
 * with the conservative default safety posture, so a bulk-create
 * seeds rows, an unfiltered {@code DELETE /audit-logs} is rejected
 * with HTTP 422, and a filtered {@code DELETE /audit-logs?actionEq=…}
 * issues exactly one prepared statement (verified via Hibernate
 * {@code Statistics}).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, HibernateStatisticsTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class AuditLogBulkFT {

    /** The HTTP base path for the generated audit-log controller. */
    private static final String AUDIT_LOGS_PATH = "/api/audit-logs";

    /** The body-driven bulk sub-path. */
    private static final String AUDIT_LOGS_BULK_PATH = "/api/audit-logs/bulk";

    /** {@code items} envelope field name. */
    private static final String ITEMS = "items";

    /** {@code action} component name in the entity DTO bodies and the {@code actionEq} filter prefix. */
    private static final String ACTION_FIELD = "action";

    /** {@code recordedAt} component name in the entity DTO bodies. */
    private static final String RECORDED_AT_FIELD = "recordedAt";

    /** {@code successCount} BulkResult JSON path. */
    private static final String SUCCESS_COUNT = "$.successCount";

    /** {@code affectedRows} BulkResult JSON path. */
    private static final String AFFECTED_ROWS = "$.affectedRows";

    /** HTTP 200 OK. */
    private static final int HTTP_OK = 200;

    /** HTTP 422 Unprocessable Entity — a syntactically valid request refused by a safety policy. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /** Action of the rows the tests target with the filtered delete. */
    private static final String LOGIN_ACTION = "USER_LOGIN";

    /** Action of the row the tests leave behind. */
    private static final String LOGOUT_ACTION = "USER_LOGOUT";

    /** Recorded timestamp shared by the seeded rows. */
    private static final Instant RECORDED_AT = Instant.parse("2026-01-01T00:00:00Z");

    /** Expected number of prepared statements for a single-statement filtered delete. */
    private static final long ONE_STATEMENT = 1L;

    /** Number of {@code USER_LOGIN} rows seeded by {@link #seedThreeLoginsAndOneLogout()}. */
    private static final int LOGIN_ROW_COUNT = 3;

    /** Number of {@code USER_LOGOUT} rows seeded by {@link #seedThreeLoginsAndOneLogout()}. */
    private static final int LOGOUT_ROW_COUNT = 1;

    /** Total rows seeded by {@link #seedThreeLoginsAndOneLogout()} (three logins plus one logout). */
    private static final int SEEDED_ROW_COUNT = LOGIN_ROW_COUNT + LOGOUT_ROW_COUNT;

    /** REST test client wired to the running application. */
    @Autowired
    private RestTestClient client;

    /** Entity manager factory used to seed, inspect and clean test data. */
    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void setUp() {

        try (EntityManager em = emf.createEntityManager()) {

            em.getTransaction().begin();
            em.createQuery("delete from AuditLogEntity").executeUpdate();
            em.getTransaction().commit();
        }
    }

    private long countAuditLogs() {

        try (EntityManager em = emf.createEntityManager()) {

            return em.createQuery("select count(a) from AuditLogEntity a", Long.class).getSingleResult();
        }
    }

    private static Map<String, Object> auditLog(final String action) {

        return Map.of(ACTION_FIELD, action, RECORDED_AT_FIELD, RECORDED_AT.toString());
    }

    private void seedThreeLoginsAndOneLogout() {

        client.post()
            .uri(AUDIT_LOGS_BULK_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(ITEMS,
                List.of(auditLog(LOGIN_ACTION), auditLog(LOGIN_ACTION), auditLog(LOGIN_ACTION),
                    auditLog(LOGOUT_ACTION))))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK)
            .expectBody()
            .jsonPath(SUCCESS_COUNT)
            .isEqualTo(SEEDED_ROW_COUNT);
    }

    @Test
    void shouldDeleteEveryMatchingRowInOnePreparedStatementOnFilteredDelete() {

        seedThreeLoginsAndOneLogout();

        HibernateStatisticsTestConfig.assertQueryCount(emf, ONE_STATEMENT,
            () -> client.delete()
                .uri(AUDIT_LOGS_PATH + "?" + ACTION_FIELD + "Eq=" + LOGIN_ACTION)
                .exchange()
                .expectStatus()
                .isEqualTo(HTTP_OK)
                .expectBody()
                .jsonPath(AFFECTED_ROWS)
                .isEqualTo(LOGIN_ROW_COUNT));

        assertThat(countAuditLogs()).isEqualTo(LOGOUT_ROW_COUNT);
    }

    @Test
    void shouldRefuseTheWholeFilteredDeleteAndWriteNothingWhenMoreRowsMatchThanTheCapAllows() {

        final int tooMany = AuditLog.MAX_AFFECTED_ROWS + 1;
        final List<Map<String, Object>> logins = new ArrayList<>();

        for (int index = 0; index < tooMany; index++) {

            logins.add(auditLog(LOGIN_ACTION));
        }
        client.post()
            .uri(AUDIT_LOGS_BULK_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(Map.of(ITEMS, logins))
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_OK);

        client.delete()
            .uri(AUDIT_LOGS_PATH + "?" + ACTION_FIELD + "Eq=" + LOGIN_ACTION)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_UNPROCESSABLE_ENTITY);

        assertThat(countAuditLogs()).isEqualTo(tooMany);
    }

    @Test
    void shouldRejectUnfilteredDeleteWhenFilterRequiredPolicyEnforces() {

        seedThreeLoginsAndOneLogout();

        client.delete().uri(AUDIT_LOGS_PATH).exchange().expectStatus().isEqualTo(HTTP_UNPROCESSABLE_ENTITY);

        assertThat(countAuditLogs()).isEqualTo(SEEDED_ROW_COUNT);
    }
}
