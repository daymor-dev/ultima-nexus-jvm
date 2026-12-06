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

import java.util.Map;
import java.util.Objects;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;

/**
 * Drives the generated routes as one tenant or another, and reads what each tenant's schema stored underneath them.
 *
 * <p>
 * The rows are counted with plain SQL naming the tenant's schema, around the generated adapters and the routing
 * data source, so an assertion on where a row was written does not rest on the code under test.
 * </p>
 *
 * @param  client the client reaching the running application.
 * @param  jdbc   the plain SQL access to the same database.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record SchemaRequests(RestTestClient client, JdbcTemplate jdbc) {

    /** The header the tenant runtime resolves the tenant from. */
    static final String TENANT_HEADER = "X-Tenant-Id";

    /** One tenant. */
    static final String ACME = "acme";

    /** The other tenant. */
    static final String GLOBEX = "globex";

    /** The start of a statement counting the rows of a table. */
    private static final String COUNT_FROM = "SELECT COUNT(*) FROM ";

    /** The condition selecting a row by its id, bound as text. */
    private static final String BY_ID = " WHERE id = CAST(? AS uuid)";

    /** The JSON object a created row answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /**
     * Gives both tenants a schema holding the application's tables, and empties the tables of both.
     *
     * @param provisioner creates and migrates a tenant's schema.
     * @param jdbc        the plain SQL access to the database.
     * @param tables      the tables to empty in each schema, children first.
     */
    static void provisionBothTenants(
        final TenantSchemaProvisioner provisioner, final JdbcTemplate jdbc, final String... tables) {

        provisioner.provision(ACME);
        provisioner.provision(GLOBEX);
        emptyBothTenants(jdbc, tables);
    }

    /**
     * Empties the tables of both tenants' schemas, so a suite leaves nothing for the suites that run after it.
     *
     * @param jdbc   the plain SQL access to the database.
     * @param tables the tables to empty in each schema, children first.
     */
    static void emptyBothTenants(final JdbcTemplate jdbc, final String... tables) {

        for (final String tenant: new String[] {
            ACME, GLOBEX
        }) {

            for (final String table: tables) {

                jdbc.update("DELETE FROM " + tenant + '.' + table);
            }
        }
    }

    /**
     * Creates a row as a tenant and returns its id.
     *
     * @param  tenant     the tenant the request names.
     * @param  collection the collection route.
     * @param  body       the JSON body.
     * @return            the created row's id.
     */
    String create(final String tenant, final String collection, final String body) {

        final Map<String,
            Object> created = client.post()
                .uri(collection)
                .header(TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created, "a created row answers its representation").get("id"));
    }

    /**
     * Reads a route as a tenant and returns the body.
     *
     * @param  tenant the tenant the request names.
     * @param  uri    the route.
     * @return        the body.
     */
    String read(final String tenant, final String uri) {

        return Objects.requireNonNull(client.get()
            .uri(uri)
            .header(TENANT_HEADER, tenant)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody(), "a read answers a document");
    }

    /**
     * Returns how many rows with the id a tenant's schema holds, read around the generated adapters.
     *
     * @param  tenant the tenant whose schema is read.
     * @param  table  the table.
     * @param  id     the row's id.
     * @return        {@code 1} when the tenant's schema stores the row, {@code 0} otherwise.
     */
    long storedRows(final String tenant, final String table, final String id) {

        return Objects.requireNonNull(jdbc.queryForObject(COUNT_FROM + tenant + '.' + table + BY_ID, Long.class, id));
    }

    /**
     * Returns how many rows a table holds in a tenant's schema, read around the generated adapters.
     *
     * @param  tenant the tenant whose schema is read.
     * @param  table  the table.
     * @return        the count of rows in the tenant's table.
     */
    long rows(final String tenant, final String table) {

        return Objects.requireNonNull(jdbc.queryForObject(COUNT_FROM + tenant + '.' + table, Long.class));
    }

    /**
     * Returns how many rows a table holds in the default schema, which no tenant's request reaches.
     *
     * @param  table the table.
     * @return       the count of rows in the default schema's table.
     */
    long sharedRows(final String table) {

        return Objects.requireNonNull(jdbc.queryForObject(COUNT_FROM + "public." + table, Long.class));
    }
}
