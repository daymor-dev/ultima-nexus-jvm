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

package dev.daymor.ultimanexus.jvm.test.functional.spring.namedprojection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.FTJpaTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

/**
 * Functional test interface asserting that a named-projection by-id read of a JPA-persisted entity runs a single
 * prepared statement.
 *
 * <p>
 * The count is read from Hibernate's statistics through the entity manager factory, so only an entity persisted
 * through JPA composes this interface; an R2DBC, JDBC or jOOQ entity has no Hibernate session to observe and gets
 * {@link FTNamedProjectionsTest} alone.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import(HibernateStatisticsTestConfig.class)
 * class TaskFT implements FTNamedProjectionStatementCountTest {
 *
 *     // the hooks of FTNamedProjectionsTest
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTNamedProjectionsTest
 * @since  0.9.0
 */
public interface FTNamedProjectionStatementCountTest extends FTNamedProjectionsTest, FTJpaTestBase {

    /** Single-statement budget for the projected by-id query — proves no N+1 on relationship-traversed leaves. */
    long EXPECTED_QUERY_COUNT = 1L;

    @Test
    @DisplayName("GET {basePath}/{id}/{view} executes a single prepared statement (no N+1 on traversed leaves)")
    default void shouldExecuteSingleStatementForProjectionByIdQuery() {

        final String idPath = seedProjectionRow();
        final HttpTestClient client = requestClient();

        for (final ProjectionScenario scenario: projectionScenarios()) {

            HibernateStatisticsTestConfig.assertQueryCount(getEntityManagerFactory(), EXPECTED_QUERY_COUNT,
                () -> client.get()
                    .uri(getBasePath() + "/" + idPath + "/" + scenario.byIdSegment())
                    .exchange()
                    .expectStatus()
                    .isOk()
                    .expectBody()
                    .jsonPath(JSON_ID)
                    .isEqualTo(idPath));
        }
    }
}
