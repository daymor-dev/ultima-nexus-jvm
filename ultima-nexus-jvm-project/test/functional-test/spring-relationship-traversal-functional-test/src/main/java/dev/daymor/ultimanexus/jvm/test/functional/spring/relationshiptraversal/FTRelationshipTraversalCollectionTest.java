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

/**
 * The no-duplicate contract of a traversal that reaches a leaf inside a relationship collection.
 *
 * <p>
 * Such a predicate compiles to an {@code EXISTS} subquery, so an owner with several matching elements appears
 * once. The generator mixes this suite in only for a {@code @ManyToMany}, element-collection or inverse
 * traversal, since a one-hop singular traversal cannot produce duplicate rows.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class ArticleFT implements FTRelationshipTraversalCollectionTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/articles";
 *     }
 *
 *     // ... seedTraversalDataset(), traversalScenario()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTRelationshipTraversalTest
 * @since  0.9.0
 */
public interface FTRelationshipTraversalCollectionTest extends FTRelationshipTraversalTest {

    @Test
    @DisplayName("GET ?<base>In=<match> returns a matching owner once even when several of its elements match")
    default void shouldNotReturnDuplicatesWhenSeveralCollectionElementsMatch() {

        seedTraversalDataset();
        final TraversalScenario scenario = traversalScenario();

        requestClient().get()
            .uri(builder -> builder.path(getBasePath())
                .queryParam(scenario.inComponent(), scenario.matchValue(), scenario.otherValue())
                .queryParam("total", true)
                .build())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(matchedOwnersPath())
            .isEqualTo(scenario.matchCount() + scenario.otherCount());
    }
}
