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

package dev.daymor.ultimanexus.jvm.test.functional.spring.count;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.FTJpaTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.jpa.HibernateStatisticsTestConfig;

/**
 * Functional test interface for the {@code GET /count} surface emitted
 * on an entity that opts into {@code @Queryable(count = true)}.
 *
 * <p>
 * {@code GET {basePath}/count} returns the total row count and must
 * execute exactly one prepared statement — a single {@code SELECT
 * COUNT(*)} with no per-row N+1. The concrete FT seeds a deterministic
 * set of rows through a cold {@code EntityManager} (so the statement
 * count is observed against a cold persistence cache) and the default
 * test asserts both the returned value and the single-statement budget.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the seeding hook (persists a few rows and returns
 * the count). The concrete FT must {@code @Import
 * HibernateStatisticsTestConfig} so the statement count can be observed.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTCountQueryStatisticsTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public long seedCountRows() {
 *
 *         // persist a few rows and return how many
 *         return 3;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTJpaTestBase
 * @since  0.9.0
 */
public interface FTCountQueryStatisticsTest extends FTJpaTestBase {

    /** Sub-path of the count endpoint appended to the entity's base path. */
    String COUNT_PATH = "/count";

    /** Single-statement budget for a count query — proves a single {@code SELECT COUNT}, no N+1. */
    long EXPECTED_QUERY_COUNT = 1L;

    /**
     * Persists a deterministic set of rows through a cold
     * {@code EntityManager} and returns how many.
     *
     * @return The number of seeded rows.
     */
    long seedCountRows();

    /**
     * Seeds rows and asserts {@code GET /count} returns that count in a
     * single prepared statement.
     */
    @Test
    @DisplayName("GET /count returns the seeded count in a single prepared statement (no N+1)")
    default void shouldReturnSeededCountInSingleStatement() {

        final long seeded = seedCountRows();
        HibernateStatisticsTestConfig.assertQueryCount(getEntityManagerFactory(), EXPECTED_QUERY_COUNT,
            () -> requestClient().get()
                .uri(getBasePath() + COUNT_PATH)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Long.class)
                .isEqualTo(seeded));
    }
}
