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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschemareactive;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.StatusAssertions;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaProvisioner;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the R2DBC adapters of a schema-isolated entity serve every route from the request's tenant's own schema, on
 * the reactive stack.
 *
 * <p>
 * The tenant the header names is bound in the Reactor context at the edge, and the framework's connection factory
 * selects the schema of that tenant for every connection the request's pipeline checks out, through a pool that
 * lends the same physical connections to every tenant. Each case gives both tenants a parcel with the same code,
 * then acts as one tenant against the other's row: a read, a list, a count, a filter, an aggregate, an update, a
 * patch and a delete each answer as if the row did not exist. A request naming no tenant, or a schema every tenant
 * shares, is refused.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ReactiveStack.WEB_APPLICATION_TYPE)
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class ParcelSchemaFT {

    /** The header the tenant runtime resolves the tenant from. */
    private static final String TENANT_HEADER = "X-Tenant-Id";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** The generated parcel collection. */
    private static final String PARCELS = "/api/parcels";

    /** The RFC 7396 merge-patch media type the generated patch route accepts. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The code both tenants give their first parcel. */
    private static final String FIRST = "P-1";

    /** The code a foreign update tries to give the other tenant's parcel. */
    private static final String TAKEN = "TAKEN";

    /** The code of the second parcel only one tenant owns. */
    private static final String SECOND = "P-2";

    /** The weight of the lightest parcel. */
    private static final int LIGHT = 5;

    /** The weight of the middle parcel. */
    private static final int MEDIUM = 10;

    /** The weight of the heaviest parcel. */
    private static final int HEAVY = 20;

    /** The aggregate route counting a collection, relative to it. */
    private static final String AGGREGATE_COUNT = "/aggregate?aggregate=count()";

    /** The count route, relative to a collection. */
    private static final String COUNT = "/count";

    /** The JSON object a created row answers. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {};

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** Creates and migrates a tenant's schema. */
    @Autowired
    private TenantSchemaProvisioner provisioner;

    /** Reaches the running application. */
    private WebTestClient client;

    @BeforeEach
    void setUp() {

        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        provisioner.provision(ACME);
        provisioner.provision(GLOBEX);

        clear();
    }

    @AfterEach
    void tearDown() {

        clear();
    }

    private void clear() {

        for (final String tenant: new String[] {
            ACME, GLOBEX
        }) {

            for (final String row: ids(tenant)) {

                client.delete()
                    .uri(PARCELS + '/' + row)
                    .header(TENANT_HEADER, tenant)
                    .exchange()
                    .expectStatus()
                    .is2xxSuccessful();
            }
        }
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenant() {

        final String acme = create(ACME, parcel(FIRST, MEDIUM));
        final String globex = create(GLOBEX, parcel(FIRST, HEAVY));

        assertThat(acme).isNotEqualTo(globex);
        assertThat(read(ACME, PARCELS + '/' + acme)).contains(FIRST).contains(String.valueOf(MEDIUM));
        assertThat(read(GLOBEX, PARCELS + '/' + globex)).contains(FIRST).contains(String.valueOf(HEAVY));
    }

    @Test
    void shouldAnswerAnotherTenantsParcelAsMissingOnEveryRoute() {

        final String acme = create(ACME, parcel(FIRST, MEDIUM));
        create(GLOBEX, parcel(FIRST, HEAVY));

        status(GLOBEX, client.get().uri(PARCELS + '/' + acme)).isNotFound();
        status(GLOBEX,
            client.put().uri(PARCELS + '/' + acme).contentType(MediaType.APPLICATION_JSON).bodyValue(parcel(TAKEN, 1)))
            .isNotFound();
        status(GLOBEX,
            client.patch()
                .uri(PARCELS + '/' + acme)
                .contentType(MERGE_PATCH)
                .bodyValue("{\"code\":\"%s\"}".formatted(TAKEN)))
            .isNotFound();
        status(GLOBEX, client.delete().uri(PARCELS + '/' + acme)).isNotFound();

        assertThat(read(ACME, PARCELS + '/' + acme)).as("the row survives every foreign write")
            .contains(FIRST)
            .doesNotContain(TAKEN);
    }

    @Test
    void shouldKeepAnotherTenantsParcelsOutOfListsCountsFiltersAndAggregates() {

        final String acme = create(ACME, parcel(FIRST, MEDIUM));
        create(ACME, parcel(SECOND, LIGHT));
        final String globex = create(GLOBEX, parcel(FIRST, HEAVY));

        assertThat(read(GLOBEX, PARCELS)).contains(globex).doesNotContain(acme).doesNotContain(SECOND);
        assertThat(read(GLOBEX, PARCELS + COUNT).trim()).isEqualTo("1");
        assertThat(read(ACME, PARCELS + COUNT).trim()).isEqualTo("2");
        assertThat(read(GLOBEX, PARCELS + "?codeEq=" + FIRST)).contains(globex).doesNotContain(acme);
        assertThat(read(GLOBEX, PARCELS + AGGREGATE_COUNT)).contains("\"count\":1");
        assertThat(read(ACME, PARCELS + AGGREGATE_COUNT)).contains("\"count\":2");
    }

    @Test
    void shouldRefuseRequestNamingNoTenantOrOneSharedSchema() {

        create(ACME, parcel(FIRST, MEDIUM));

        client.get().uri(PARCELS).exchange().expectStatus().isBadRequest();
        client.post()
            .uri(PARCELS)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(parcel("NOBODY", 1))
            .exchange()
            .expectStatus()
            .isBadRequest();

        for (final String shared: new String[] {
            "public", "pg_catalog", "information_schema", "acme; DROP SCHEMA acme CASCADE"
        }) {

            client.get().uri(PARCELS).header(TENANT_HEADER, shared).exchange().expectStatus().isBadRequest();
        }
        assertThat(read(ACME, PARCELS + COUNT).trim()).isEqualTo("1");
    }

    private String create(final String tenant, final String body) {

        final Map<String,
            Object> created = client.post()
                .uri(PARCELS)
                .header(TENANT_HEADER, tenant)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return String.valueOf(Objects.requireNonNull(created, "a created row answers its representation").get("id"));
    }

    private String read(final String tenant, final String uri) {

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

    private List<String> ids(final String tenant) {

        final Map<String,
            Object> page = client.get()
                .uri(PARCELS)
                .header(TENANT_HEADER, tenant)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();
        final List<?> rows = (List<?>) Objects.requireNonNull(page, "a list answers a page").get("content");

        return Objects.requireNonNull(rows, "a page carries its content")
            .stream()
            .map(row -> String.valueOf(((Map<?, ?>) row).get("id")))
            .toList();
    }

    private static StatusAssertions status(final String tenant, final WebTestClient.RequestHeadersSpec<?> request) {

        return request.header(TENANT_HEADER, tenant).exchange().expectStatus();
    }

    private static String parcel(final String code, final int weight) {

        return "{\"code\":\"%s\",\"weight\":%d}".formatted(code, weight);
    }
}
