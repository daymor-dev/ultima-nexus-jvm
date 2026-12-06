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
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the many-to-many link of two {@code @TenantScoped} reactive entities is read, created and removed only for
 * pairs of the caller's tenant.
 *
 * <p>
 * The join table holds two identifiers and nothing else, so the port asks the confined adapter whether both rows are
 * the caller's before it touches a pair. A carrier or a lane of another tenant answers as a missing one on the link,
 * the unlink, the per-pair probe and the page of linked lanes, and the pair of the owning tenant is untouched by the
 * refused requests.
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
class CarrierLinkTenantFT {

    /** The body of the carrier both tenants create. */
    private static final String FAST = "{\"name\":\"fast\"}";

    /** The body of the lane both tenants create. */
    private static final String NORTH = "{\"name\":\"north\"}";

    /** The segment of a carrier's lanes. */
    private static final String LANES_SEGMENT = "/lanes";

    /** The generated carrier collection. */
    private static final String CARRIERS = "/api/carriers";

    /** The generated lane collection. */
    private static final String LANES = "/api/lanes";

    /** The lanes' segment below a carrier. */
    private static final String LANE_SEGMENT = "/lanes/";

    /** The join table. */
    private static final String JOIN_TABLE = "carrier_lane";

    /** The status a row of another tenant answers, exactly as a missing one does. */
    private static final int NOT_FOUND = 404;

    /** The status of a successful read or probe. */
    private static final int OK = 200;

    /** The status of a link or unlink that changed the pair. */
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
    void shouldLinkAndListOnlyPairsOfTheCallersTenant() {

        final String carrier = requests.create(TenantRequests.ACME, CARRIERS, FAST);
        final String lane = requests.create(TenantRequests.ACME, LANES, NORTH);
        final String otherLane = requests.create(TenantRequests.GLOBEX, LANES, NORTH);

        assertThat(requests.status(TenantRequests.ACME, HttpMethod.PUT, CARRIERS + '/' + carrier + LANE_SEGMENT + lane))
            .isIn(OK, NO_CONTENT);
        assertThat(
            requests.status(TenantRequests.ACME, HttpMethod.HEAD, CARRIERS + '/' + carrier + LANE_SEGMENT + lane))
            .isEqualTo(OK);
        assertThat(requests.read(TenantRequests.ACME, CARRIERS + '/' + carrier + LANES_SEGMENT)).contains(lane)
            .doesNotContain(otherLane);

        assertThat(
            requests.status(TenantRequests.ACME, HttpMethod.PUT, CARRIERS + '/' + carrier + LANE_SEGMENT + otherLane))
            .as("another tenant's lane reads as missing")
            .isEqualTo(NOT_FOUND);
        assertThat(pairs(carrier)).isOne();
    }

    @Test
    void shouldAnswerAnotherTenantsCarrierAsMissingOnEveryLinkRoute() {

        final String carrier = requests.create(TenantRequests.ACME, CARRIERS, FAST);
        final String lane = requests.create(TenantRequests.ACME, LANES, NORTH);
        final String globexLane = requests.create(TenantRequests.GLOBEX, LANES, "{\"name\":\"south\"}");
        requests.status(TenantRequests.ACME, HttpMethod.PUT, CARRIERS + '/' + carrier + LANE_SEGMENT + lane);
        final String route = CARRIERS + '/' + carrier + LANE_SEGMENT;

        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.PUT, route + globexLane)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.DELETE, route + lane)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.HEAD, route + lane)).isEqualTo(NOT_FOUND);
        assertThat(requests.status(TenantRequests.GLOBEX, HttpMethod.GET, CARRIERS + '/' + carrier + LANES_SEGMENT))
            .isEqualTo(NOT_FOUND);

        assertThat(pairs(carrier)).as("the owning tenant's pair is untouched").isOne();
        assertThat(requests.status(TenantRequests.ACME, HttpMethod.DELETE, route + lane)).isIn(OK, NO_CONTENT);
        assertThat(pairs(carrier)).isZero();
    }

    private long pairs(final String carrier) {

        return java.util.Objects
            .requireNonNull(database.sql("SELECT COUNT(*) FROM " + JOIN_TABLE + " WHERE carrier_id = CAST(:id AS uuid)")
                .bind("id", carrier)
                .mapValue(Long.class)
                .one()
                .block());
    }
}
