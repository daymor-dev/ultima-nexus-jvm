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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema;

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
 * Proves the jOOQ adapters of a schema-isolated entity serve every route from the request's tenant's own schema.
 *
 * <p>
 * jOOQ renders the tables without their schema, so the connection the framework routes to the tenant's schema decides
 * which rows a statement reaches. Both tenants keep a ledger with the same code; acting as one tenant against the
 * other's ledger, a read, a list, a count, a filter, an aggregate, an update, a patch and a (soft) delete each answer
 * as if the row did not exist, the row keeps its values and stays visible to its own tenant, and a request that names
 * no tenant is refused.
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
class LedgerSchemaFT {

    /** The generated ledger collection. */
    private static final String LEDGERS = "/api/ledgers";

    /** The RFC 7396 merge-patch media type the generated patch route accepts. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The ledger table. */
    private static final String LEDGER_TABLE = "ledger";

    /** The code both tenants give their main ledger. */
    private static final String MAIN = "MAIN";

    /** The code a foreign update tries to give the other tenant's ledger. */
    private static final String STOLEN = "STOLEN";

    /** The code of the second ledger only one tenant owns. */
    private static final String PETTY = "PETTY";

    /** The count route, relative to a collection. */
    private static final String COUNT = "/count";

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
        SchemaRequests.provisionBothTenants(provisioner, jdbc, LEDGER_TABLE);
    }

    @AfterEach
    void tearDown() {

        SchemaRequests.emptyBothTenants(requests.jdbc(), LEDGER_TABLE);
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenantInItsOwnSchema() {

        final String acme = requests.create(SchemaRequests.ACME, LEDGERS, ledger(MAIN, 10));
        final String globex = requests.create(SchemaRequests.GLOBEX, LEDGERS, ledger(MAIN, 20));

        assertThat(requests.storedRows(SchemaRequests.ACME, LEDGER_TABLE, acme)).isOne();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, LEDGER_TABLE, acme)).isZero();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, LEDGER_TABLE, globex)).isOne();
        assertThat(requests.sharedRows(LEDGER_TABLE)).as("the default schema holds no tenant's row").isZero();
    }

    @Test
    void shouldAnswerAnotherTenantsLedgerAsMissingOnEveryRoute() {

        final String acme = requests.create(SchemaRequests.ACME, LEDGERS, ledger(MAIN, 10));

        client.get()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();
        client.put()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ledger(acme, STOLEN, 0))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.patch()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MERGE_PATCH)
            .body("{\"code\":\"%s\"}".formatted(STOLEN))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(requests.read(SchemaRequests.ACME, LEDGERS + '/' + acme)).as("still visible, unchanged")
            .contains(MAIN)
            .doesNotContain(STOLEN);
    }

    @Test
    void shouldKeepAnotherTenantsLedgersOutOfListsCountsFiltersAndAggregates() {

        final String acme = requests.create(SchemaRequests.ACME, LEDGERS, ledger(MAIN, 10));
        requests.create(SchemaRequests.ACME, LEDGERS, ledger(PETTY, 1));
        final String globex = requests.create(SchemaRequests.GLOBEX, LEDGERS, ledger(MAIN, 20));

        assertThat(requests.read(SchemaRequests.GLOBEX, LEDGERS)).contains(globex)
            .doesNotContain(acme)
            .doesNotContain(PETTY);
        assertThat(requests.read(SchemaRequests.GLOBEX, LEDGERS + COUNT).trim()).isEqualTo("1");
        assertThat(requests.read(SchemaRequests.ACME, LEDGERS + COUNT).trim()).isEqualTo("2");
        assertThat(requests.read(SchemaRequests.GLOBEX, LEDGERS + "?codeEq=" + MAIN)).contains(globex)
            .doesNotContain(acme);
        assertThat(requests.read(SchemaRequests.GLOBEX, LEDGERS + "/aggregate?aggregate=count()"))
            .contains("\"count\":1");
    }

    @Test
    void shouldSoftDeleteOnlyTheCallersOwnLedger() {

        final String acme = requests.create(SchemaRequests.ACME, LEDGERS, ledger(MAIN, 10));
        final String globex = requests.create(SchemaRequests.GLOBEX, LEDGERS, ledger(MAIN, 20));

        client.delete()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.ACME)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        assertThat(requests.storedRows(SchemaRequests.ACME, LEDGER_TABLE, acme)).as("a soft delete keeps the row")
            .isOne();
        client.get()
            .uri(LEDGERS + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.ACME)
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(requests.read(SchemaRequests.GLOBEX, LEDGERS + '/' + globex)).contains(MAIN);
    }

    @Test
    void shouldRefuseRequestNamingNoTenant() {

        client.get().uri(LEDGERS).exchange().expectStatus().isBadRequest();
    }

    private static String ledger(final String code, final long balance) {

        return "{\"code\":\"%s\",\"balance\":%d}".formatted(code, balance);
    }

    private static String ledger(final String id, final String code, final long balance) {

        return "{\"id\":\"%s\",\"code\":\"%s\",\"balance\":%d}".formatted(id, code, balance);
    }
}
