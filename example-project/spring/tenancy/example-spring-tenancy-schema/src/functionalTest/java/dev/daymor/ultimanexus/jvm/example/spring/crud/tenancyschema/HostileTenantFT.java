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
 * Proves a caller choosing its tenant by header cannot reach a schema every tenant shares.
 *
 * <p>
 * The header names the tenant, and under the schema strategy the tenant is a schema name, so a caller could ask for
 * {@code public} (where the application's own tables and the framework's live) or {@code pg_catalog}. Each such
 * request, and each carrying a name that is no plain lower-case identifier, is refused with {@code 400} before any
 * connection is routed, and the tenant the header names after a refusal still reads only its own rows.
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
class HostileTenantFT {

    /** The generated branch collection. */
    private static final String BRANCHES = "/api/branches";

    /** The branch table. */
    private static final String BRANCH_TABLE = "branch";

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
        SchemaRequests.provisionBothTenants(provisioner, jdbc, BRANCH_TABLE);
    }

    @AfterEach
    void tearDown() {

        SchemaRequests.emptyBothTenants(requests.jdbc(), BRANCH_TABLE);
    }

    @Test
    void shouldRefuseTheTenantNamingTheSharedSchema() {

        requests.create(SchemaRequests.ACME, BRANCHES, "{\"code\":\"HQ\",\"headcount\":1}");

        for (final String shared: new String[] {
            "public", "PUBLIC", "pg_catalog", "information_schema", "pg_temp"
        }) {

            client.get()
                .uri(BRANCHES)
                .header(SchemaRequests.TENANT_HEADER, shared)
                .exchange()
                .expectStatus()
                .isBadRequest();
            client.post()
                .uri(BRANCHES)
                .header(SchemaRequests.TENANT_HEADER, shared)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"code\":\"INTRUDER\",\"headcount\":1}")
                .exchange()
                .expectStatus()
                .isBadRequest();
        }
        assertThat(requests.sharedRows(BRANCH_TABLE)).as("nothing reached the default schema").isZero();
        assertThat(requests.rows(SchemaRequests.ACME, BRANCH_TABLE)).isOne();
    }

    @Test
    void shouldRefuseTheTenantThatIsNoPlainSchemaName() {

        for (final String hostile: new String[] {
            "acme; DROP SCHEMA acme CASCADE", "acme\"", "ac me", "1acme", "acme.public"
        }) {

            client.get()
                .uri(BRANCHES)
                .header(SchemaRequests.TENANT_HEADER, hostile)
                .exchange()
                .expectStatus()
                .isBadRequest();
        }
        assertThat(requests.read(SchemaRequests.ACME, BRANCHES + "/count").trim()).isEqualTo("0");
    }
}
