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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end functional test of the audit columns of an auditable Spring Data JDBC entity, against a real PostgreSQL
 * through the generated MVC controller, service and JDBC adapter.
 *
 * <p>
 * The cases decide what {@code auditable = true} promises on this store: a created row records when and by whom it was
 * created and last modified, from the same mark, the author being the signed-in principal the framework's
 * Spring Security auditor resolves; a rewrite or a patch moves the last-modification columns and leaves
 * the
 * creation columns where they were; the {@code Last-Modified} a read answers is the recorded last-modification instant;
 * and no member of the request can set an audit column.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
class WaybillAuditFT {

    /** The base path the {@code Waybill} entity is exposed at. */
    private static final String PATH = "/api/waybills";

    /** The path template of a waybill addressed by id. */
    private static final String BY_ID = PATH + "/{id}";

    /** The number property of the request and response bodies. */
    private static final String NUMBER = "number";

    /** The audit columns of one waybill row. */
    private static final String AUDIT_ROW
        = "SELECT created_at, created_by, last_modified_at, last_modified_by " + "FROM waybill WHERE id = :id";

    /** The body type of a JSON object. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** The subject of the token every request carries: the author the audit columns must record. */
    private static final String HARBOUR_MASTER = "harbour-master";

    /** The bearer-token scheme prefix. */
    private static final String BEARER = "Bearer ";

    /** The application's client, which carries no credential. */
    @Autowired
    private RestTestClient anonymous;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** Drives the running application over HTTP, signed in as the harbour master. */
    private RestTestClient client;

    /** Reads the audit columns the application stored. */
    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void signIn() {

        client = anonymous.mutate()
            .defaultHeader(HttpHeaders.AUTHORIZATION, BEARER + jwtTestFactory.mintForSubject(HARBOUR_MASTER, "USER"))
            .build();
    }

    @Test
    void shouldRecordWhenAndByWhomWaybillWasCreatedAndLastModifiedFromOneMark() {

        final UUID id = create(unique());

        final Audit audit = audit(id);

        assertThat(audit.createdAt()).isNotNull();
        assertThat(audit.lastModifiedAt()).as("a new row is created and last modified by the same write")
            .isEqualTo(audit.createdAt());
        assertThat(audit.createdBy()).isEqualTo(HARBOUR_MASTER);
        assertThat(audit.lastModifiedBy()).isEqualTo(HARBOUR_MASTER);
    }

    @Test
    void shouldMoveLastModifiedAndKeepCreatedWhenRewritten() {

        final UUID id = create(unique());
        final Audit created = audit(id);

        put(id, unique());
        final Audit rewritten = audit(id);

        assertThat(rewritten.createdAt()).as("the creation instant is written once").isEqualTo(created.createdAt());
        assertThat(rewritten.createdBy()).isEqualTo(created.createdBy());
        assertThat(rewritten.lastModifiedAt()).as("the rewrite moved the last-modification instant")
            .isAfter(created.lastModifiedAt());
    }

    @Test
    void shouldMoveLastModifiedAndKeepCreatedWhenPatched() {

        final UUID id = create(unique());
        final Audit created = audit(id);

        client.patch()
            .uri(BY_ID, id)
            .contentType(MediaType.valueOf("application/merge-patch+json"))
            .body(body(unique()))
            .exchange()
            .expectStatus()
            .isOk();
        final Audit patched = audit(id);

        assertThat(patched.createdAt()).isEqualTo(created.createdAt());
        assertThat(patched.lastModifiedAt()).isAfter(created.lastModifiedAt());
    }

    @Test
    void shouldAnswerTheRecordedLastModifiedInstantOnRead() {

        final UUID id = create(unique());

        final String lastModified = client.get()
            .uri(BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(JSON_OBJECT)
            .returnResult()
            .getResponseHeaders()
            .getFirst(HttpHeaders.LAST_MODIFIED);

        assertThat(lastModified).as("a read answers the Last-Modified validator").isNotBlank();
        final Instant answered = ZonedDateTime.parse(lastModified, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();

        assertThat(answered).as("the validator is the recorded instant, to the second HTTP dates keep")
            .isEqualTo(audit(id).lastModifiedAt().truncatedTo(ChronoUnit.SECONDS));
    }

    @Test
    void shouldIgnoreAuditColumnsTheRequestSupplies() {

        client.post()
            .uri(PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(body(unique(), "\"createdBy\":\"mallory\""))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private UUID create(final String number) {

        final Map<String,
            Object> created = client.post()
                .uri(PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body(number))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        assertThat(created).as("a created waybill answers its representation").isNotNull();

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    private void put(final UUID id, final String number) {

        client.put()
            .uri(BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .body("{\"" + NUMBER + "\":\"" + number + "\"}")
            .exchange()
            .expectStatus()
            .isOk();
    }

    private Audit audit(final UUID id) {

        return jdbc.sql(AUDIT_ROW)
            .param("id", id)
            .query((rs, row) -> new Audit(rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getString("created_by"), rs.getObject("last_modified_at", OffsetDateTime.class).toInstant(),
                rs.getString("last_modified_by")))
            .single();
    }

    // A request body naming the property, and the extra members a case adds to it.
    private static String body(final String number, final String... extra) {

        final StringBuilder json = new StringBuilder("{\"number\":\"").append(number).append('"');

        for (final String member: extra) {

            json.append(',').append(member);
        }
        return json.append('}').toString();
    }

    // Each case names its waybills with a number of its own, so no case sees another case's rows.
    private static String unique() {

        return "waybill-" + UUID.randomUUID();
    }

    /**
     * The audit columns of one stored row.
     *
     * @param createdAt      when the row was created.
     * @param createdBy      who created the row.
     * @param lastModifiedAt when the row was last written.
     * @param lastModifiedBy who last wrote the row.
     */
    private record Audit(Instant createdAt, String createdBy, Instant lastModifiedAt, String lastModifiedBy) {

    }
}
