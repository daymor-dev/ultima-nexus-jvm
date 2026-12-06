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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational;

import javax.sql.DataSource;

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

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the jOOQ adapter of a soft-deleting {@code @TenantScoped} entity confines every route to the request's
 * tenant.
 *
 * <p>
 * The open-source jOOQ edition has no tenant filter, so the generated adapter states the tenant itself. Both tenants
 * keep a ledger with the same code; acting as one tenant against the other's ledger, a read, a list, a count, a
 * filter, an aggregate, an update, a patch and a (soft) delete each answer as if the row did not exist, the row keeps
 * its
 * values and stays visible to its own tenant, and a request that names no tenant is refused.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false", "ultima-nexus.tenancy.resolver=HEADER"
})
@ActiveProfiles("test")
class LedgerTenantFT {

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

    /** The tenant-aware request helper. */
    private TenantRequests requests;

    @BeforeEach
    void setUp() {

        requests = new TenantRequests(client, new JdbcTemplate(dataSource));
        new JdbcTemplate(dataSource).update("DELETE FROM ledger");
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenantUnderTheRequestsTenant() {

        final String acme = requests.create(TenantRequests.ACME, LEDGERS, ledger(MAIN, 10));
        final String globex = requests.create(TenantRequests.GLOBEX, LEDGERS, ledger(MAIN, 20));

        assertThat(requests.storedTenant(LEDGER_TABLE, acme)).isEqualTo(TenantRequests.ACME);
        assertThat(requests.storedTenant(LEDGER_TABLE, globex)).isEqualTo(TenantRequests.GLOBEX);
    }

    @Test
    void shouldAnswerAnotherTenantsLedgerAsMissingOnEveryRoute() {

        final String acme = requests.create(TenantRequests.ACME, LEDGERS, ledger(MAIN, 10));

        client.get()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();
        client.put()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.GLOBEX)
            .contentType(MediaType.APPLICATION_JSON)
            .body(ledger(acme, STOLEN, 0))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.patch()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.GLOBEX)
            .contentType(MERGE_PATCH)
            .body("{\"code\":\"%s\"}".formatted(STOLEN))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(requests.read(TenantRequests.ACME, LEDGERS + '/' + acme)).as("still visible, unchanged")
            .contains(MAIN)
            .doesNotContain(STOLEN);
    }

    @Test
    void shouldKeepAnotherTenantsLedgersOutOfListsCountsFiltersAndAggregates() {

        final String acme = requests.create(TenantRequests.ACME, LEDGERS, ledger(MAIN, 10));
        requests.create(TenantRequests.ACME, LEDGERS, ledger(PETTY, 1));
        final String globex = requests.create(TenantRequests.GLOBEX, LEDGERS, ledger(MAIN, 20));

        assertThat(requests.read(TenantRequests.GLOBEX, LEDGERS)).contains(globex)
            .doesNotContain(acme)
            .doesNotContain(PETTY);
        assertThat(requests.read(TenantRequests.GLOBEX, LEDGERS + COUNT).trim()).isEqualTo("1");
        assertThat(requests.read(TenantRequests.ACME, LEDGERS + COUNT).trim()).isEqualTo("2");
        assertThat(requests.read(TenantRequests.GLOBEX, LEDGERS + "?codeEq=" + MAIN)).contains(globex)
            .doesNotContain(acme);
        assertThat(requests.read(TenantRequests.GLOBEX, LEDGERS + "/aggregate?aggregate=count()"))
            .contains("\"count\":1");
    }

    @Test
    void shouldSoftDeleteOnlyTheCallersOwnLedger() {

        final String acme = requests.create(TenantRequests.ACME, LEDGERS, ledger(MAIN, 10));

        client.delete()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        assertThat(requests.storedRows(LEDGER_TABLE, acme)).as("a soft delete keeps the row").isOne();
        client.get()
            .uri(LEDGERS + '/' + acme)
            .header(TenantRequests.TENANT_HEADER, TenantRequests.ACME)
            .exchange()
            .expectStatus()
            .isNotFound();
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
