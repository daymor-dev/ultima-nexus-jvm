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

import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Drives the generated reactive routes as one tenant or another, and reads what the database stored underneath them.
 *
 * <p>
 * The stored rows are read with plain SQL, around the generated adapters, so an assertion on the tenant a row was
 * written under does not rest on the code under test.
 * </p>
 *
 * @param  client   the client reaching the running application.
 * @param  database the plain SQL access to the same database.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
record TenantRequests(WebTestClient client, DatabaseClient database) {

    /** The header the tenant runtime resolves the tenant from. */
    static final String TENANT_HEADER = "X-Tenant-Id";

    /** One tenant. */
    static final String ACME = "acme";

    /** The other tenant. */
    static final String GLOBEX = "globex";

    /** The identifier property of a row. */
    static final String ID = "id";

    /** The condition selecting a row by its id, bound as text. */
    private static final String BY_ID = " WHERE id = CAST(:id AS uuid)";

    /** The binding of the identifier in the plain SQL statements. */
    private static final String ID_BINDING = "id";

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
                .bodyValue(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created, "a created row answers its representation").get(ID));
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
     * Sends a request as a tenant and returns its status code.
     *
     * @param  tenant the tenant the request names, {@code null} for none.
     * @param  method the HTTP method.
     * @param  uri    the route.
     * @param  type   the body's media type, {@code null} for no body.
     * @param  body   the body.
     * @return        the response status code.
     */
    int status(
        final @Nullable String tenant, final HttpMethod method, final String uri, final @Nullable MediaType type,
        final @Nullable String body) {

        final WebTestClient.RequestBodySpec request = client.method(method).uri(uri);

        if (tenant != null) {

            request.header(TENANT_HEADER, tenant);
        }
        final WebTestClient.ResponseSpec response;

        if (type == null) {

            response = request.exchange();
        } else {

            response = request.contentType(type).bodyValue(Objects.requireNonNull(body, "a body")).exchange();
        }
        return response.returnResult(String.class).getStatus().value();
    }

    /**
     * Sends a request without a body as a tenant and returns its status code.
     *
     * @param  tenant the tenant the request names, {@code null} for none.
     * @param  method the HTTP method.
     * @param  uri    the route.
     * @return        the response status code.
     */
    int status(final @Nullable String tenant, final HttpMethod method, final String uri) {

        return status(tenant, method, uri, null, null);
    }

    /**
     * Returns the tenant a stored row carries, read around the generated adapters.
     *
     * @param  table the table.
     * @param  id    the row's id.
     * @return       the tenant column's value.
     */
    String storedTenant(final String table, final String id) {

        return database.sql("SELECT tenant_id FROM " + table + BY_ID)
            .bind(ID_BINDING, id)
            .mapValue(String.class)
            .one()
            .block();
    }

    /**
     * Returns how many rows a table holds with the given id across every tenant, read around the generated adapters.
     *
     * @param  table the table.
     * @param  id    the row's id.
     * @return       {@code 1} when the row is stored, {@code 0} otherwise.
     */
    long storedRows(final String table, final String id) {

        return Objects.requireNonNull(database.sql("SELECT COUNT(*) FROM " + table + BY_ID)
            .bind(ID_BINDING, id)
            .mapValue(Long.class)
            .one()
            .block());
    }

    /**
     * Returns the value of a column of a stored row, read around the generated adapters.
     *
     * @param  table  the table.
     * @param  column the column.
     * @param  id     the row's id.
     * @return        the column's text.
     */
    String storedColumn(final String table, final String column, final String id) {

        return database.sql("SELECT " + column + " FROM " + table + BY_ID)
            .bind(ID_BINDING, id)
            .mapValue(String.class)
            .one()
            .block();
    }

    /**
     * Empties the tables the example's functional tests write, around the generated adapters.
     */
    void clean() {

        for (final String table: new String[] {
            "carrier_lane", "pallet", "carrier", "lane", "depot", "notice"
        }) {

            database.sql("DELETE FROM " + table).fetch().rowsUpdated().block();
        }
    }
}
