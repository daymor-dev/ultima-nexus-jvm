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
 * Proves the Spring Data JDBC adapters of a schema-isolated entity serve every route from the request's tenant's own
 * schema.
 *
 * <p>
 * Each case gives both tenants a branch with the same code, the way two tenants of a SaaS application name their head
 * office alike, then acts as one tenant against the other's row: a read, a list, a count, a filter, an aggregate, an
 * update, a patch and a delete each answer as if the row did not exist, and the row is untouched in its own
 * tenant's schema. Nothing is ever written to the default schema. A shipment may not name another tenant's branch.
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
class BranchSchemaFT {

    /** The table of shipments. */
    private static final String SHIPMENT_TABLE = "shipment";

    /** The generated branch collection. */
    private static final String BRANCHES = "/api/branches";

    /** The generated shipment collection. */
    private static final String SHIPMENTS = "/api/shipments";

    /** The RFC 7396 merge-patch media type the generated patch route accepts. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The branch table. */
    private static final String BRANCH_TABLE = "branch";

    /** The code both tenants give their head office. */
    private static final String HQ = "HQ";

    /** The code a foreign update tries to give the other tenant's branch. */
    private static final String TAKEN = "TAKEN";

    /** The code of the second branch only one tenant owns. */
    private static final String DEPOT = "DEPOT";

    /** The count route, relative to a collection. */
    private static final String COUNT = "/count";

    /** The aggregate route counting the rows, relative to a collection. */
    private static final String AGGREGATE_COUNT = "/aggregate?aggregate=count()";

    /** The headcount of the first tenant's head office. */
    private static final int ACME_HEADCOUNT = 3;

    /** The headcount of the second tenant's head office. */
    private static final int GLOBEX_HEADCOUNT = 5;

    /** The headcount of the depot. */
    private static final int DEPOT_HEADCOUNT = 7;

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
        SchemaRequests.provisionBothTenants(provisioner, jdbc, SHIPMENT_TABLE, BRANCH_TABLE);
    }

    @AfterEach
    void tearDown() {

        SchemaRequests.emptyBothTenants(requests.jdbc(), SHIPMENT_TABLE, BRANCH_TABLE);
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenantInItsOwnSchema() {

        final String acme = requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));
        final String globex = requests.create(SchemaRequests.GLOBEX, BRANCHES, branch(HQ, GLOBEX_HEADCOUNT));

        assertThat(requests.storedRows(SchemaRequests.ACME, BRANCH_TABLE, acme)).isOne();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, BRANCH_TABLE, acme)).isZero();
        assertThat(requests.storedRows(SchemaRequests.GLOBEX, BRANCH_TABLE, globex)).isOne();
        assertThat(requests.sharedRows(BRANCH_TABLE)).as("the default schema holds no tenant's row").isZero();
    }

    @Test
    void shouldAnswerAnotherTenantsBranchAsMissingOnEveryRoute() {

        final String acme = requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));
        requests.create(SchemaRequests.GLOBEX, BRANCHES, branch(HQ, GLOBEX_HEADCOUNT));

        client.get()
            .uri(BRANCHES + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();
        client.put()
            .uri(BRANCHES + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MediaType.APPLICATION_JSON)
            .body(branch(acme, TAKEN, 1))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.patch()
            .uri(BRANCHES + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MERGE_PATCH)
            .body(codePatch(TAKEN))
            .exchange()
            .expectStatus()
            .isNotFound();
        client.delete()
            .uri(BRANCHES + '/' + acme)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .exchange()
            .expectStatus()
            .isNotFound();

        assertThat(requests.storedRows(SchemaRequests.ACME, BRANCH_TABLE, acme))
            .as("the row survives every foreign write")
            .isOne();
        assertThat(requests.read(SchemaRequests.ACME, BRANCHES + '/' + acme)).contains(HQ).doesNotContain(TAKEN);
    }

    @Test
    void shouldKeepAnotherTenantsBranchesOutOfListsCountsFiltersAndAggregates() {

        final String acme = requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));
        requests.create(SchemaRequests.ACME, BRANCHES, branch(DEPOT, DEPOT_HEADCOUNT));
        final String globex = requests.create(SchemaRequests.GLOBEX, BRANCHES, branch(HQ, GLOBEX_HEADCOUNT));

        assertThat(requests.read(SchemaRequests.GLOBEX, BRANCHES)).contains(globex)
            .doesNotContain(acme)
            .doesNotContain(DEPOT);
        assertThat(requests.read(SchemaRequests.GLOBEX, BRANCHES + COUNT).trim()).isEqualTo("1");
        assertThat(requests.read(SchemaRequests.ACME, BRANCHES + COUNT).trim()).isEqualTo("2");
        assertThat(requests.read(SchemaRequests.GLOBEX, BRANCHES + "?codeEq=" + HQ)).contains(globex)
            .doesNotContain(acme);
        assertThat(requests.read(SchemaRequests.GLOBEX, BRANCHES + AGGREGATE_COUNT)).contains("\"count\":1");
        assertThat(requests.read(SchemaRequests.ACME, BRANCHES + AGGREGATE_COUNT)).contains("\"count\":2");
    }

    @Test
    void shouldRefuseTheSameUniqueCodeTwiceInOneTenantButNotAcrossTenants() {

        requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));

        client.post()
            .uri(BRANCHES)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.ACME)
            .contentType(MediaType.APPLICATION_JSON)
            .body(branch(HQ, 1))
            .exchange()
            .expectStatus()
            .is4xxClientError();
        requests.create(SchemaRequests.GLOBEX, BRANCHES, branch(HQ, GLOBEX_HEADCOUNT));
    }

    @Test
    void shouldRefuseShipmentNamingAnotherTenantsBranchAsMissing() {

        final String acme = requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));
        final String globex = requests.create(SchemaRequests.GLOBEX, BRANCHES, branch(HQ, GLOBEX_HEADCOUNT));

        client.post()
            .uri(SHIPMENTS)
            .header(SchemaRequests.TENANT_HEADER, SchemaRequests.GLOBEX)
            .contentType(MediaType.APPLICATION_JSON)
            .body(shipment(acme))
            .exchange()
            .expectStatus()
            .isNotFound();
        assertThat(requests.rows(SchemaRequests.GLOBEX, SHIPMENT_TABLE))
            .as("nothing is stored for the refused shipment")
            .isZero();

        requests.create(SchemaRequests.GLOBEX, SHIPMENTS, shipment(globex));
        assertThat(requests.read(SchemaRequests.ACME, SHIPMENTS)).doesNotContain(globex);
    }

    @Test
    void shouldRefuseRequestNamingNoTenant() {

        requests.create(SchemaRequests.ACME, BRANCHES, branch(HQ, ACME_HEADCOUNT));

        client.get().uri(BRANCHES).exchange().expectStatus().isBadRequest();
        client.post()
            .uri(BRANCHES)
            .contentType(MediaType.APPLICATION_JSON)
            .body(branch("NOBODY", 1))
            .exchange()
            .expectStatus()
            .isBadRequest();
        assertThat(requests.sharedRows(BRANCH_TABLE)).isZero();
    }

    private static String branch(final String code, final int headcount) {

        return "{\"code\":\"%s\",\"headcount\":%d}".formatted(code, headcount);
    }

    private static String branch(final String id, final String code, final int headcount) {

        return "{\"id\":\"%s\",\"code\":\"%s\",\"headcount\":%d}".formatted(id, code, headcount);
    }

    private static String codePatch(final String code) {

        return "{\"code\":\"%s\"}".formatted(code);
    }

    private static String shipment(final String branch) {

        return "{\"label\":\"crates\",\"branch\":{\"id\":\"%s\"}}".formatted(branch);
    }
}
