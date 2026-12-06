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

import java.nio.charset.StandardCharsets;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves, on the reactive stack over R2DBC ({@code Docket}), that a deduplicated attachment of a
 * {@code @TenantScoped} row is the tenant's own.
 *
 * <p>
 * Two tenants upload the same bytes: each gets an object under its own key prefix and a ledger row of its own with
 * one reference, so neither upload is deduplicated against the other. One tenant's repeated uploads share one object
 * and count each reference, and removing a file gives its reference back without touching the other tenant's file.
 * The ledger is read with plain SQL, around the generated service.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ReactiveStack.WEB_APPLICATION_TYPE)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.tenancy.resolver=HEADER"
})
class DocketDedupeTenantFT {

    /** The parameter binding a tenant. */
    private static final String TENANT = "tenant";

    /** The generated docket collection. */
    private static final String DOCKETS = "/api/dockets";

    /** The files segment below a docket. */
    private static final String FILES = "/files";

    /** The ledger of shared objects. */
    private static final String LEDGER = "docket_file_blob";

    /** The bytes both tenants upload. */
    private static final byte[] PAGE = "the same scanned page".getBytes(StandardCharsets.UTF_8);

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Reads the file rows and the ledger around the generated service. */
    @Autowired
    private DatabaseClient database;

    @Test
    void shouldKeepEachTenantsObjectAndLedgerRowApartWhenBothUploadTheSameBytes() {

        // Arrange
        final TenantRequests requests = requests();
        final String acmeDocket = requests.create(TenantRequests.ACME, DOCKETS, body());
        final String globexDocket = requests.create(TenantRequests.GLOBEX, DOCKETS, body());

        // Act
        final String acmeFile = upload(TenantRequests.ACME, acmeDocket);
        final String globexFile = upload(TenantRequests.GLOBEX, globexDocket);

        // Assert
        assertThat(keyOf(acmeFile)).startsWith("acme/");
        assertThat(keyOf(globexFile)).startsWith("globex/").isNotEqualTo(keyOf(acmeFile));
        assertThat(refs(TenantRequests.ACME, acmeFile)).isOne();
        assertThat(refs(TenantRequests.GLOBEX, globexFile)).as("not a share of the other tenant's").isOne();

        // Clean up
        remove(TenantRequests.ACME, acmeDocket);
        remove(TenantRequests.GLOBEX, globexDocket);
    }

    @Test
    void shouldShareOneObjectBetweenTheUploadsOfOneTenantAndRemoveItWithTheLastReference() {

        // Arrange
        final TenantRequests requests = requests();
        final String first = requests.create(TenantRequests.ACME, DOCKETS, body());
        final String second = requests.create(TenantRequests.ACME, DOCKETS, body());
        final String firstFile = upload(TenantRequests.ACME, first);
        final String secondFile = upload(TenantRequests.ACME, second);

        // Act, Assert
        assertThat(keyOf(secondFile)).isEqualTo(keyOf(firstFile));
        assertThat(refs(TenantRequests.ACME, firstFile)).isEqualTo(2);
        delete(TenantRequests.ACME, first, firstFile);
        assertThat(refs(TenantRequests.ACME, secondFile)).isOne();
        download(TenantRequests.ACME, second, secondFile).expectStatus().isOk();
        delete(TenantRequests.ACME, second, secondFile);
        assertThat(ledgerRows(TenantRequests.ACME)).isZero();

        // Clean up
        remove(TenantRequests.ACME, first);
        remove(TenantRequests.ACME, second);
    }

    @Test
    void shouldLetTheTenantRemoveOnlyItsOwnFile() {

        // Arrange
        final TenantRequests requests = requests();
        final String acmeDocket = requests.create(TenantRequests.ACME, DOCKETS, body());
        final String globexDocket = requests.create(TenantRequests.GLOBEX, DOCKETS, body());
        final String acmeFile = upload(TenantRequests.ACME, acmeDocket);
        final String globexFile = upload(TenantRequests.GLOBEX, globexDocket);

        // Act
        delete(TenantRequests.ACME, acmeDocket, acmeFile);
        delete(TenantRequests.ACME, acmeDocket, globexFile);

        // Assert
        download(TenantRequests.GLOBEX, globexDocket, globexFile).expectStatus().isOk();
        assertThat(refs(TenantRequests.GLOBEX, globexFile)).isOne();
        download(TenantRequests.ACME, globexDocket, globexFile).expectStatus().isNotFound();

        // Clean up
        remove(TenantRequests.ACME, acmeDocket);
        remove(TenantRequests.GLOBEX, globexDocket);
    }

    private TenantRequests requests() {

        return new TenantRequests(client(), database);
    }

    private WebTestClient client() {

        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private static String body() {

        return "{\"reference\":\"dedupe probe\"}";
    }

    private void remove(final String tenant, final String docket) {

        client().delete()
            .uri(DOCKETS + '/' + docket)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();
    }

    private String upload(final String tenant, final String docket) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part("file", new ByteArrayResource(PAGE))
            .filename("page.bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);

        return Objects.requireNonNull(client().post()
            .uri(DOCKETS + '/' + docket + FILES)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .body(BodyInserters.fromMultipartData(builder.build()))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody()).replace("\"", "");
    }

    private WebTestClient.ResponseSpec download(final String tenant, final String docket, final String file) {

        return client().get()
            .uri(DOCKETS + '/' + docket + FILES + '/' + file)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .exchange();
    }

    private void delete(final String tenant, final String docket, final String file) {

        client().delete()
            .uri(DOCKETS + '/' + docket + FILES + '/' + file)
            .header(TenantRequests.TENANT_HEADER, tenant)
            .exchange()
            .returnResult(Void.class);
    }

    private String keyOf(final String file) {

        return Objects.requireNonNull(database.sql("SELECT storage_key FROM docket_file WHERE id = CAST(:id AS uuid)")
            .bind("id", file)
            .map(row -> row.get(0, String.class))
            .one()
            .block());
    }

    // The ledger row of the tenant for the content the file holds.
    private int refs(final String tenant, final String file) {

        return Objects.requireNonNull(database
            .sql("SELECT refs FROM "
                + LEDGER
                + " WHERE tenant_id = :tenant AND content_hash = (SELECT content_hash FROM docket_file "
                + "WHERE id = CAST(:id AS uuid))")
            .bind(TENANT, tenant)
            .bind("id", file)
            .map(row -> row.get(0, Integer.class))
            .one()
            .block());
    }

    private long ledgerRows(final String tenant) {

        return Objects.requireNonNull(database.sql("SELECT COUNT(*) FROM " + LEDGER + " WHERE tenant_id = :tenant")
            .bind(TENANT, tenant)
            .map(row -> row.get(0, Long.class))
            .one()
            .block());
    }
}
