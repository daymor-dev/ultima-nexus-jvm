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

package dev.daymor.ultimanexus.jvm.test.functional.spring.expand;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.FTJpaTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

/**
 * Functional test interface for the {@code ?expand=} fetch-graph
 * surface emitted on the {@code findAll} endpoint of an entity that
 * exposes a to-one relationship and opts into querying.
 *
 * <p>
 * {@code GET {basePath}?expand=<relationship>} applies a JPA
 * fetch-graph hint so the relationship is pre-loaded with the page
 * rows — the whole page is fetched in a single prepared statement,
 * eliminating the per-row N+1 that lazy access would otherwise cause.
 * An unknown {@code ?expand=} attribute (a typo) is rejected with a
 * 400 rather than silently ignored.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the seeding hook (persists a few rows and
 * returns the count) and the relationship hook (the to-one attribute
 * name to expand). The concrete FT must
 * {@code @Import HibernateStatisticsTestConfig} so the statement count
 * can be observed.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class DepartmentFT implements FTExpandTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/departments";
 *     }
 *
 *     @Override
 *     public long seedExpandableRows() {
 *
 *         // persist a few rows and return how many
 *         return 3;
 *     }
 *
 *     @Override
 *     public String expandableRelationship() {
 *
 *         return "company";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTJpaTestBase
 * @since  0.9.0
 */
public interface FTExpandTest extends FTJpaTestBase {

    /** Wire-form prefix introducing the {@code ?expand=} query parameter. */
    String EXPAND_QUERY = "?expand=";

    /** An attribute name that does not exist on any entity, driving the 400 case. */
    String UNKNOWN_RELATIONSHIP = "doesNotExist";

    /** Single-statement budget for an expanded page query — proves no N+1 on the fetched relationship. */
    long EXPECTED_QUERY_COUNT = 1L;

    /**
     * Persists a deterministic set of rows and returns how many.
     *
     * @return The number of seeded rows.
     */
    long seedExpandableRows();

    /**
     * Returns the to-one relationship attribute name to expand.
     *
     * @return The expandable relationship name.
     */
    String expandableRelationship();

    @Test
    @DisplayName("GET ?expand=<relationship> fetches the page in a single prepared statement (no N+1)")
    default void shouldFetchExpandedRelationshipInSingleStatement() {

        seedExpandableRows();
        HibernateStatisticsTestConfig.assertQueryCount(getEntityManagerFactory(), EXPECTED_QUERY_COUNT,
            () -> requestClient().get()
                .uri(getBasePath() + EXPAND_QUERY + expandableRelationship())
                .exchange()
                .expectStatus()
                .isOk());
    }

    @Test
    @DisplayName("GET ?expand=<unknown> is rejected with a 400")
    default void shouldRejectUnknownExpandAttributeWith400() {

        seedExpandableRows();
        requestClient().get()
            .uri(getBasePath() + EXPAND_QUERY + UNKNOWN_RELATIONSHIP)
            .exchange()
            .expectStatus()
            .isBadRequest();
    }
}
