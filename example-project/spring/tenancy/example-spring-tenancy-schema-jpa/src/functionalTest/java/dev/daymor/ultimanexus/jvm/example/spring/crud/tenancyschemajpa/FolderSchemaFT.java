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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemajpa;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the JPA stack of a schema-isolated entity serves every route from the request's tenant's own schema.
 *
 * <p>
 * Each case gives both tenants a folder with the same code, then acts as one tenant against the other's row: a read,
 * a list, a count, a filter, an update, a patch and a delete each answer as if the row did not exist, and the row is
 * untouched in its own tenant's schema. Nothing is ever written to the default schema, and a request naming no
 * tenant, or a schema every tenant shares, is refused before Hibernate opens a session.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class FolderSchemaFT {

    /** The generated folder collection. */
    private static final String FOLDERS = "/api/folders";

    /** The RFC 7396 merge-patch media type the generated patch route accepts. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The folder table. */
    private static final String FOLDER_TABLE = "folder";

    /** The code both tenants give their first folder. */
    private static final String TAX = "TAX";

    /** The code a foreign update tries to give the other tenant's folder. */
    private static final String TAKEN = "TAKEN";

    /** The code of the second folder only one tenant owns. */
    private static final String LEASE = "LEASE";

    /** The count route, relative to a collection. */
    private static final String COUNT = "/count";

    /** The page count of the first tenant's folder. */
    private static final int ACME_PAGES = 3;

    /** The page count of the second tenant's folder. */
    private static final int GLOBEX_PAGES = 5;

    /** The page count of the lease. */
    private static final int LEASE_PAGES = 7;

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** The database the application writes. */
    @Autowired
    private DataSource dataSource;

    /** Creates and migrates a tenant's schema. */
    @Autowired
    private TenantSchemaProvisioner provisioner;

    /** The tenant-aware request helper. */
    private SchemaRequests requests;

    @BeforeEach
    void setUp() {

        final JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        requests = new SchemaRequests(client, jdbc);
        SchemaRequests.provisionBothTenants(provisioner, jdbc, FOLDER_TABLE);
    }

    @AfterEach
    void tearDown() {

        SchemaRequests.emptyBothTenants(requests.jdbc(), FOLDER_TABLE);
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenantInItsOwnSchema() {

        final String acme = requests.create(SchemaRequests.ACME, FOLDERS, folder(TAX, ACME_PAGES));
        final String globex = requests.create(SchemaRequests.GLOBEX, FOLDERS, folder(TAX, GLOBEX_PAGES));

        assertThat(requests.storedRows(SchemaRequests.ACME, FOLDER_TABLE, acme)).isOne();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, FOLDER_TABLE, acme)).isZero();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, FOLDER_TABLE, globex)).isOne();
        assertThat(requests.sharedRows(FOLDER_TABLE)).as("the default schema holds no tenant's row").isZero();
    }

    @Test
    void shouldAnswerAnotherTenantsFolderAsMissingOnEveryRoute() {

        final String acme = requests.create(SchemaRequests.ACME, FOLDERS, folder(TAX, ACME_PAGES));
        requests.create(SchemaRequests.GLOBEX, FOLDERS, folder(TAX, GLOBEX_PAGES));

        client.get()
            .uri(FOLDERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();
        client.put()
            .uri(FOLDERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MediaType.APPLICATION_JSON)
            .body(folder(TAKEN, 1))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.patch()
            .uri(FOLDERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MERGE_PATCH)
            .body("{\"code\":\"%s\"}".formatted(TAKEN))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete()
            .uri(FOLDERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(requests.storedRows(SchemaRequests.ACME, FOLDER_TABLE, acme))
            .as("the row survives every foreign write")
            .isOne();
        assertThat(requests.read(SchemaRequests.ACME, FOLDERS + '/' + acme)).contains(TAX).doesNotContain(TAKEN);
    }

    @Test
    void shouldKeepAnotherTenantsFoldersOutOfListsCountsAndFilters() {

        final String acme = requests.create(SchemaRequests.ACME, FOLDERS, folder(TAX, ACME_PAGES));
        requests.create(SchemaRequests.ACME, FOLDERS, folder(LEASE, LEASE_PAGES));
        final String globex = requests.create(SchemaRequests.GLOBEX, FOLDERS, folder(TAX, GLOBEX_PAGES));

        assertThat(requests.read(SchemaRequests.GLOBEX, FOLDERS)).contains(globex)
            .doesNotContain(acme)
            .doesNotContain(LEASE);
        assertThat(requests.read(SchemaRequests.GLOBEX, FOLDERS + COUNT).trim()).isEqualTo("1");
        assertThat(requests.read(SchemaRequests.ACME, FOLDERS + COUNT).trim()).isEqualTo("2");
        assertThat(requests.read(SchemaRequests.GLOBEX, FOLDERS + "?codeEq=" + TAX)).contains(globex)
            .doesNotContain(acme);
    }

    @Test
    void shouldRefuseTheSameUniqueCodeTwiceInOneTenantButNotAcrossTenants() {

        requests.create(SchemaRequests.ACME, FOLDERS, folder(TAX, ACME_PAGES));

        client.post()
            .uri(FOLDERS)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.ACME)
            .contentType(MediaType.APPLICATION_JSON)
            .body(folder(TAX, 1))
            .exchange()
            .expectStatus()
            .is4xxClientError();
        requests.create(SchemaRequests.GLOBEX, FOLDERS, folder(TAX, GLOBEX_PAGES));
    }

    @Test
    void shouldRefuseRequestNamingNoTenantOrOneSharedSchema() {

        requests.create(SchemaRequests.ACME, FOLDERS, folder(TAX, ACME_PAGES));

        client.get().uri(FOLDERS).exchange().expectStatus().isBadRequest();
        client.post()
            .uri(FOLDERS)
            .contentType(MediaType.APPLICATION_JSON)
            .body(folder("NOBODY", 1))
            .exchange()
            .expectStatus()
            .isBadRequest();

        for (final String shared: new String[] {
            "public", "pg_catalog", "information_schema"
        }) {

            client.get()
                .uri(FOLDERS)
                .header(SchemaRequests.TENANT_HEADER, shared)
                .exchange()
                .expectStatus()
                .isBadRequest();
        }
        assertThat(requests.sharedRows(FOLDER_TABLE)).isZero();
    }

    private static String folder(final String code, final int pages) {

        return "{\"code\":\"%s\",\"pages\":%d}".formatted(code, pages);
    }
}
