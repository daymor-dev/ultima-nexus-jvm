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

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.HttpGraphQlTester;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@code @TenantScoped} narrows every GraphQL field of a reactive entity to the active tenant, which the
 * {@code /graphql} endpoint resolves from the same header as a REST call and hands to the data fetchers through the
 * Reactor context.
 *
 * <p>
 * Each case pairs the active tenant's own row, which the query reaches, with the other tenant's row, which it does
 * not: a refusal alone would also pass if the query could reach nothing.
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
class LaneGraphQlTenantFT {

    /** The parameter binding a tenant. */
    private static final String TENANT = "tenant";

    /** The paged lane query. */
    private static final String LIST = "{ lanes(first: 100) { edges { node { name } } } }";

    /** The mutation filing a lane. */
    private static final String CREATE = "mutation { createLane(input: {name: \"globex lane\"}) { id } }";

    /** The lane only one tenant holds. */
    private static final String ACME_LANE = "acme lane";

    /** The lane the other tenant holds. */
    private static final String GLOBEX_LANE = "globex lane";

    /** The randomly assigned reactive server port. */
    @LocalServerPort
    private int port;

    /** The plain SQL access to the database the application writes. */
    @Autowired
    private DatabaseClient database;

    @BeforeEach
    void clearLanes() {

        database.sql("DELETE FROM lane").fetch().rowsUpdated().block();
    }

    @Test
    void shouldQueryOnlyTheActiveTenantsLanes() {

        seed(TenantRequests.ACME, ACME_LANE);
        seed(TenantRequests.GLOBEX, GLOBEX_LANE);

        final List<String> seen = as(TenantRequests.ACME).document(LIST)
            .execute()
            .path("lanes.edges[*].node.name")
            .entityList(String.class)
            .get();

        assertThat(seen).containsExactly(ACME_LANE);
    }

    @Test
    void shouldFileLaneUnderTheActiveTenant() {

        as(TenantRequests.GLOBEX).document(CREATE).execute().path("createLane.id").hasValue();

        assertThat(namesOf(TenantRequests.GLOBEX)).containsExactly(GLOBEX_LANE);
        assertThat(namesOf(TenantRequests.ACME)).isEmpty();
    }

    private HttpGraphQlTester as(final String tenant) {

        final WebTestClient client = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + port + "/graphql")
            .defaultHeader(TenantRequests.TENANT_HEADER, tenant)
            .build();

        return HttpGraphQlTester.create(client);
    }

    private void seed(final String tenant, final String name) {

        database.sql("INSERT INTO lane (id, name, tenant_id) VALUES (:id, :name, :tenant)")
            .bind("id", UUID.randomUUID())
            .bind("name", name)
            .bind(TENANT, tenant)
            .fetch()
            .rowsUpdated()
            .block();
    }

    private List<String> namesOf(final String tenant) {

        return database.sql("SELECT name FROM lane WHERE tenant_id = :tenant")
            .bind(TENANT, tenant)
            .mapValue(String.class)
            .all()
            .collectList()
            .block();
    }
}
