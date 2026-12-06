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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the R2DBC adapter of a soft-deleting {@code @TenantScoped} entity confines every route to the tenant of the
 * request's pipeline.
 *
 * <p>
 * Both tenants keep a depot with the same code. Acting as one tenant against the other's depot, a read, a list, a
 * count, a filter, an aggregate, an update, a patch, a delete, a restore and a read of the audit trail each answer as
 * if the row did not exist, the row keeps its values and stays visible to its own tenant, and a request that names no
 * tenant is refused.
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
@ActiveProfiles("test")
class DepotTenantFT {

    /** The capacity of the depot both tenants create. */
    private static final int CAPACITY = 30;

    /** The history segment of a depot's address. */
    private static final String HISTORY = "/history";

    /** The restore segment of a depot's address. */
    private static final String RESTORE = "/restore";

    /** The generated depot collection. */
    private static final String DEPOTS = "/api/depots";

    /** The RFC 7396 merge-patch media type the generated patch route accepts. */
    private static final MediaType MERGE_PATCH = MediaType.parseMediaType("application/merge-patch+json");

    /** The depot table. */
    private static final String DEPOT_TABLE = "depot";

    /** The code both tenants give their main depot. */
    private static final String MAIN = "MAIN";

    /** The code a foreign update tries to give the other tenant's depot. */
    private static final String STOLEN = "STOLEN";

    /** The code of the second depot only one tenant owns. */
    private static final String ANNEX = "ANNEX";

    /** The count route, relative to a collection. */
    private static final String COUNT = "/count";

    /** The trash listing of the soft-deleted depots. */
    private static final String TRASH = DEPOTS + "/deleted";

    /** The status a row of another tenant answers, exactly as a missing one does. */
    private static final int NOT_FOUND = 404;

    /** The status of a duplicate unique code. */
    private static final int CONFLICT = 409;

    /** The status of a successful read. */
    private static final int OK = 200;

    /** The status of a request naming no tenant. */
    private static final int BAD_REQUEST = 400;

    /** The status of a successful removal or restore. */
    private static final int NO_CONTENT = 204;

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The plain SQL access to the database the application writes. */
    @Autowired
    private DatabaseClient database;

    /** The tenant-aware request helper. */
    private TenantRequests requests;

    @BeforeEach
    void setUp() {

        requests
            = new TenantRequests(WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build(), database);
        requests.clean();
    }

    @Test
    void shouldStoreTheSameUniqueCodeOnceForEachTenantUnderThePipelinesTenant() {

        final String acme = requests.create(TenantRequests.ACME, DEPOTS, depot(MAIN, 10));
        final String globex = requests.create(TenantRequests.GLOBEX, DEPOTS, depot(MAIN, 20));

        assertThat(requests.storedTenant(DEPOT_TABLE, acme)).isEqualTo(TenantRequests.ACME);
        assertThat(requests.storedTenant(DEPOT_TABLE, globex)).isEqualTo(TenantRequests.GLOBEX);
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.POST, DEPOTS, MediaType.APPLICATION_JSON,
            depot(MAIN, CAPACITY))).as("the code is unique within the tenant").isEqualTo(CONFLICT);
    }

    @Test
    void shouldAnswerAnotherTenantsDepotAsMissingOnEveryRoute() {

        final String acme = requests.create(TenantRequests.ACME, DEPOTS, depot(MAIN, 10));
        final String route = DEPOTS + '/' + acme;

        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, route)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.PUT, route, MediaType.APPLICATION_JSON,
            depot(acme, STOLEN, 0))).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.PATCH, route, MERGE_PATCH,
            "{\"code\":\"%s\"}".formatted(STOLEN))).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.DELETE, route)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, route + HISTORY)).as("the audit trail")
            .isEqualTo(NOT_FOUND);

        assertThat(requests.read(TenantRequests.ACME, route)).as("still visible, unchanged")
            .contains(MAIN)
            .doesNotContain(STOLEN);
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.GET, route + HISTORY)).isEqualTo(OK);
    }

    @Test
    void shouldKeepAnotherTenantsDepotsOutOfListsCountsFiltersAndAggregates() {

        final String acme = requests.create(TenantRequests.ACME, DEPOTS, depot(MAIN, 10));
        requests.create(TenantRequests.ACME, DEPOTS, depot(ANNEX, 1));
        final String globex = requests.create(TenantRequests.GLOBEX, DEPOTS, depot(MAIN, 20));

        assertThat(requests.read(TenantRequests.GLOBEX, DEPOTS)).contains(globex)
            .doesNotContain(acme)
            .doesNotContain(ANNEX);
        assertThat(requests.read(TenantRequests.GLOBEX, DEPOTS + COUNT).trim()).isEqualTo("1");
        assertThat(requests.read(TenantRequests.ACME, DEPOTS + COUNT).trim()).isEqualTo("2");
        assertThat(requests.read(TenantRequests.GLOBEX, DEPOTS + "?codeEq=" + MAIN)).contains(globex)
            .doesNotContain(acme);
        assertThat(requests.read(TenantRequests.GLOBEX, DEPOTS + "/aggregate?aggregate=count()"))
            .contains("\"count\":1");
    }

    @Test
    void shouldHideAndRestoreOnlyTheCallersOwnDepotsInTheTrash() {

        final String acme = requests.create(TenantRequests.ACME, DEPOTS, depot(MAIN, 10));
        final String globex = requests.create(TenantRequests.GLOBEX, DEPOTS, depot(MAIN, 20));

        assertThat(requests.status(TenantRequests.ACME, HttpMethod.DELETE, DEPOTS + '/' + acme)).isEqualTo(NO_CONTENT);

        assertThat(requests.storedRows(DEPOT_TABLE, acme)).as("a soft delete keeps the row").isOne();
        assertThat(requests.read(TenantRequests.ACME, TRASH)).contains(acme).doesNotContain(globex);
        assertThat(requests.read(TenantRequests.GLOBEX, TRASH)).doesNotContain(acme);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.POST, DEPOTS + '/' + acme + RESTORE))
            .as("another tenant's deleted row is not restorable")
            .isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.POST, DEPOTS + '/' + acme + RESTORE))
            .isEqualTo(NO_CONTENT);
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.GET, DEPOTS + '/' + acme)).isEqualTo(OK);
    }

    @Test
    void shouldNotHideAnotherTenantsDepotThroughTheBulkDelete() {

        final String acme = requests.create(TenantRequests.ACME, DEPOTS, depot(MAIN, 10));

        requests.status(TenantRequests.GLOBEX, HttpMethod.DELETE, DEPOTS + "/bulk", MediaType.APPLICATION_JSON,
            "{\"items\":[\"%s\"]}".formatted(acme));

        assertThat(requests.status(TenantRequests.ACME, HttpMethod.GET, DEPOTS + '/' + acme))
            .as("the depot is still visible to its own tenant")
            .isEqualTo(OK);
        assertThat(requests.read(TenantRequests.ACME, TRASH)).doesNotContain(acme);
    }

    @Test
    void shouldRefuseRequestNamingNoTenant() {

        assertThat(requests.status(null, HttpMethod.GET, DEPOTS)).isEqualTo(BAD_REQUEST);
        assertThat(requests.status(null, HttpMethod.POST, DEPOTS, MediaType.APPLICATION_JSON, depot(MAIN, 1)))
            .isEqualTo(BAD_REQUEST);
    }

    private static String depot(final String code, final int capacity) {

        return "{\"code\":\"%s\",\"capacity\":%d}".formatted(code, capacity);
    }

    private static String depot(final String id, final String code, final int capacity) {

        return "{\"id\":\"%s\",\"code\":\"%s\",\"capacity\":%d}".formatted(id, code, capacity);
    }
}
