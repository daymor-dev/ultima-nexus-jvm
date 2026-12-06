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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiptraversal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for filtering an entity by a leaf reached
 * through one of its relationships, opted in with
 * {@code @Filter(traversable = true)} on the relationship component.
 *
 * <p>
 * The generated typed filter record flattens the dotted path into a
 * camelCase component carrying the operator suffix — {@code company.name}
 * becomes {@code companyName<Op>}, {@code tags.label} becomes
 * {@code tagsLabel<Op>}. This suite drives those components over HTTP
 * against a seeded dataset:
 * </p>
 * <ul>
 * <li>{@code GET ?<base>Eq=<match>} returns every owner whose traversed
 * leaf equals the match value,</li>
 * <li>{@code GET ?<base>StartsWith=<prefix>} returns every owner whose
 * traversed leaf starts with the shared prefix,</li>
 * <li>{@code GET ?<base>Eq=<other>} returns only the owner whose
 * traversed leaf carries the distinct value.</li>
 * </ul>
 *
 * <p>
 * For a collection-element traversal (a {@code @ManyToMany} or
 * element-collection leaf) the predicate compiles to an {@code EXISTS}
 * subquery, so an owner with several matching elements appears once —
 * the {@code IN} test asserts that no-duplicate contract. It is the separate
 * {@link FTRelationshipTraversalCollectionTest}, mixed in only for such a
 * traversal: a one-hop singular traversal cannot produce duplicate rows.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class DepartmentFT implements FTRelationshipTraversalTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/departments";
 *     }
 *
 *     @Override
 *     public void seedTraversalDataset() {
 *
 *         // persist owners whose company.name is Traversalmatch / Traversalmatch / Other
 *     }
 *
 *     @Override
 *     public TraversalScenario traversalScenario() {
 *
 *         return new TraversalScenario("companyName", "Traversalmatch", "Traversal", "Other", 2, 1);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTRelationshipTraversalTest extends FTTestBase {

    /** The query parameter asking the page to count its total, which a HAL page reports in its metadata. */
    String TOTAL_PARAM = "&total=true";

    /** JSON path to the page-content array length. */
    String JSON_CONTENT_LENGTH = "$.content.length()";

    /**
     * Returns the JSON path counting the owners a page answers: the length of the page content for the raw page, and
     * the total of the page metadata for a HAL page (every request asks for the total), whose content is embedded
     * under the resource's own name.
     *
     * {@snippet :
     *
     * public String matchedOwnersPath() {
     *
     *     return "$.page.totalElements";
     * }
     * }
     *
     * @return the JSON path.
     */
    default String matchedOwnersPath() {

        return JSON_CONTENT_LENGTH;
    }

    /**
     * Persists the traversal dataset: two owners whose traversed leaf
     * matches the scenario's match value and one owner whose leaf
     * carries the distinct {@code other} value. A collection-element
     * traversal additionally gives one matching owner a second matching
     * element so the {@code IN} no-duplicate contract is exercised.
     */
    void seedTraversalDataset();

    /**
     * Returns the wire components and expected match counts the seeded
     * dataset produces.
     *
     * @return The traversal scenario.
     */
    TraversalScenario traversalScenario();

    @Test
    @DisplayName("GET ?<base>Eq=<match> returns every owner whose traversed leaf equals the match value")
    default void shouldFilterByTraversedLeafEquality() {

        seedTraversalDataset();
        final TraversalScenario scenario = traversalScenario();

        requestClient().get()
            .uri(getBasePath() + "?" + scenario.eqComponent() + "=" + scenario.matchValue() + TOTAL_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(matchedOwnersPath())
            .isEqualTo(scenario.matchCount());
    }

    @Test
    @DisplayName("GET ?<base>StartsWith=<prefix> returns every owner whose traversed leaf starts with the prefix")
    default void shouldFilterByTraversedLeafPrefix() {

        seedTraversalDataset();
        final TraversalScenario scenario = traversalScenario();

        requestClient().get()
            .uri(getBasePath() + "?" + scenario.startsWithComponent() + "=" + scenario.prefixValue() + TOTAL_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(matchedOwnersPath())
            .isEqualTo(scenario.matchCount());
    }

    @Test
    @DisplayName("GET ?<base>Eq=<other> returns only the owner carrying the distinct traversed-leaf value")
    default void shouldFilterByTraversedLeafDistinctValue() {

        seedTraversalDataset();
        final TraversalScenario scenario = traversalScenario();

        requestClient().get()
            .uri(getBasePath() + "?" + scenario.eqComponent() + "=" + scenario.otherValue() + TOTAL_PARAM)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(matchedOwnersPath())
            .isEqualTo(scenario.otherCount());
    }

    /**
     * The traversal wire component base and the match counts the seeded
     * dataset produces. The operator suffix ({@code Eq},
     * {@code StartsWith}, {@code In}) is appended to {@link #componentBase()}
     * to form the OData-style query parameter the framework registers.
     *
     * @param componentBase the camelCase-flattened component base (for
     *                      example {@code companyName} or {@code tagsLabel}).
     * @param matchValue    the traversed-leaf value two owners share.
     * @param prefixValue   the prefix the match value starts with.
     * @param otherValue    the distinct traversed-leaf value the third
     *                      owner carries.
     * @param matchCount    the number of owners matching the match value.
     * @param otherCount    the number of owners matching the other value.
     */
    record TraversalScenario(
        String componentBase, String matchValue, String prefixValue, String otherValue, int matchCount,
        int otherCount) {

        /**
         * Returns the {@code <base>Eq} component name.
         *
         * @return The equality component name.
         */
        String eqComponent() {

            return componentBase + "Eq";
        }

        /**
         * Returns the {@code <base>StartsWith} component name.
         *
         * @return The prefix component name.
         */
        String startsWithComponent() {

            return componentBase + "StartsWith";
        }

        /**
         * Returns the {@code <base>In} component name.
         *
         * @return The in-list component name.
         */
        String inComponent() {

            return componentBase + "In";
        }
    }
}
