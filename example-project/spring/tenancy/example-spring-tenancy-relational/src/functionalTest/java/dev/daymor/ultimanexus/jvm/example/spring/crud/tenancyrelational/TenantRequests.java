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

import java.util.Map;
import java.util.Objects;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Drives the generated routes as one tenant or another, and reads what the database stored underneath them.
 *
 * <p>
 * The stored rows are read with plain SQL, around the generated adapters, so an assertion on the tenant a row was
 * written under does not rest on the code under test.
 * </p>
 *
 * @param  client the client reaching the running application.
 * @param  jdbc   the plain SQL access to the same database.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record TenantRequests(RestTestClient client, JdbcTemplate jdbc) {

    /** The header the tenant runtime resolves the tenant from. */
    static final String TENANT_HEADER = "X-Tenant-Id";

    /** One tenant. */
    static final String ACME = "acme";

    /** The other tenant. */
    static final String GLOBEX = "globex";

    /** The condition selecting a row by its id, bound as text. */
    private static final String BY_ID = " WHERE id = CAST(? AS uuid)";

    /** The JSON object a created row answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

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
     * Sends a full update as a tenant, expects it refused as invalid input and returns the problem's detail.
     *
     * @param  tenant the tenant the request names.
     * @param  uri    the row's route.
     * @param  body   the JSON body.
     * @return        the problem's {@code detail}.
     */
    String refusedUpdate(final String tenant, final String uri, final String body) {

        final Map<String,
            Object> problem = client.put()
                .uri(uri)
                .header(TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(problem, "a refused update answers a problem").get("detail"));
    }

    /**
     * Returns the tenant a stored row carries, read around the generated adapters.
     *
     * @param  table the table.
     * @param  id    the row's id.
     * @return       the tenant column's value.
     */
    String storedTenant(final String table, final String id) {

        return jdbc.queryForObject("SELECT tenant_id FROM " + table + BY_ID, String.class, id);
    }

    /**
     * Returns how many rows a table holds across every tenant, read around the generated adapters.
     *
     * @param  table the table.
     * @param  id    the row's id.
     * @return       {@code 1} when the row is stored, {@code 0} otherwise.
     */
    long storedRows(final String table, final String id) {

        return Objects.requireNonNull(jdbc.queryForObject("SELECT COUNT(*) FROM " + table + BY_ID, Long.class, id));
    }
}
