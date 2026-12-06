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

import java.util.List;
import java.util.UUID;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Functional test interface for the named-projection endpoints emitted
 * when an entity declares {@code @Queryable(projections = {...})}.
 *
 * <p>
 * Each projection record contributes a dedicated five-file stack
 * exposing two endpoints rooted at the entity's REST path: a by-id
 * endpoint {@code GET {basePath}/{id}/{view}} serving a single
 * projected row (and {@code 404} when the row does not exist) and a
 * collection endpoint {@code GET {basePath}/{views}} serving a page of
 * projected rows. Every row carries exactly the projection record's
 * declared components as JSON keys; relationship-traversed components
 * surface their leaf (or {@code null} when the traversed relationship
 * is absent), never the full related entity.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the seeding hook (persists one row and returns
 * its id) and the scenario hook (one {@link ProjectionScenario} per
 * declared projection).
 * </p>
 *
 * {@snippet :
 * import java.util.List;
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class TaskFT implements FTNamedProjectionsTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/tasks";
 *     }
 *
 *     @Override
 *     public String seedProjectionRow() {
 *
 *         // persist one row and return its id as a path segment
 *         return id.toString();
 *     }
 *
 *     @Override
 *     public List<ProjectionScenario> projectionScenarios() {
 *
 *         return List.of(new ProjectionScenario("summary", "summaries", List.of("id", "description", "projectName")));
 *     }
 * }
 * }
 *
 * <p>
 * The statement-count assertion needs Hibernate's statistics, so it lives in
 * {@link FTNamedProjectionStatementCountTest}, which only a JPA-persisted entity composes.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @see    FTNamedProjectionStatementCountTest
 * @since  0.9.0
 */
public interface FTNamedProjectionsTest extends FTTestBase {

    /** JSON path to the {@code id} leaf of a single projected row. */
    String JSON_ID = "$.id";

    /** JSON path to the page-content array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /** JSON path to the {@code id} leaf of the first page-content row. */
    String JSON_CONTENT_FIRST_ID = "$.content[0].id";

    /**
     * Persists exactly one row and returns its id as a path segment so
     * the by-id projection endpoints can be exercised against it.
     *
     * @return The seeded row's id as a path segment.
     */
    String seedProjectionRow();

    /**
     * Returns one {@link ProjectionScenario} per projection record
     * declared on the entity.
     *
     * @return The declared projection scenarios.
     */
    List<ProjectionScenario> projectionScenarios();

    private String byIdPath(final String idPath, final ProjectionScenario scenario) {

        return getBasePath() + "/" + idPath + "/" + scenario.byIdSegment();
    }

    private String collectionPath(final ProjectionScenario scenario) {

        return getBasePath() + "/" + scenario.collectionSegment();
    }

    @Test
    @DisplayName("GET {basePath}/{id}/{view} returns the projected row keyed by its id")
    default void shouldReturnProjectedRowByIdKeyedById() {

        final String idPath = seedProjectionRow();
        final HttpTestClient client = requestClient();

        for (final ProjectionScenario scenario: projectionScenarios()) {

            client.get()
                .uri(byIdPath(idPath, scenario))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(JSON_ID)
                .isEqualTo(idPath);
        }
    }

    @Test
    @DisplayName("GET {basePath}/{views} returns a non-empty page of projected rows keyed by id")
    default void shouldReturnProjectedPageKeyedById() {

        seedProjectionRow();
        final HttpTestClient client = requestClient();

        for (final ProjectionScenario scenario: projectionScenarios()) {

            client.get()
                .uri(collectionPath(scenario))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(JSON_CONTENT_LENGTH)
                .value((Integer length) -> Assertions.assertThat(length).isPositive())
                .jsonPath(JSON_CONTENT_FIRST_ID)
                .exists();
        }
    }

    @Test
    @DisplayName("GET {basePath}/{missingId}/{view} returns a 404")
    default void shouldReturnNotFoundWhenProjectionByIdMisses() {

        seedProjectionRow();
        final HttpTestClient client = requestClient();

        for (final ProjectionScenario scenario: projectionScenarios()) {

            client.get()
                .uri(getBasePath() + "/" + UUID.randomUUID() + "/" + scenario.byIdSegment())
                .exchange()
                .expectStatus()
                .isNotFound();
        }
    }

    /**
     * The wire shape of one projection record's endpoints.
     *
     * @param byIdSegment       The by-id endpoint path segment (for
     *                          example {@code "summary"}).
     * @param collectionSegment The collection endpoint path segment (for
     *                          example {@code "summaries"}).
     * @param components        The projection record's component names,
     *                          in declaration order, serving as the
     *                          response JSON keys.
     */
    record ProjectionScenario(String byIdSegment, String collectionSegment, List<String> components) {

        /**
         * Defensively copies the component names.
         *
         * @param byIdSegment       the by-id endpoint path segment
         * @param collectionSegment the collection endpoint path segment
         * @param components        the projection component names
         */
        public ProjectionScenario {

            components = List.copyOf(components);
        }
    }
}
