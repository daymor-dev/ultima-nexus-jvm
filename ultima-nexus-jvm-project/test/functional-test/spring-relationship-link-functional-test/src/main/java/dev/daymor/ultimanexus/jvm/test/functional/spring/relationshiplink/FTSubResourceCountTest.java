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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiplink;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Functional test interface for {@code GET {parents}/{parentId}/{children}/count}.
 *
 * {@snippet :
 * class BookFT implements FTSubResourceCountTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceSupport
 * @since  0.9.0
 */
public interface FTSubResourceCountTest extends FTSubResourceSupport {

    /** How many children the scenario files under the counted parent. */
    int CHILDREN = 2;

    @Test
    @DisplayName("GET /{parents}/{parentId}/{children}/count counts that parent's children only")
    default void shouldCountOnlyTheChildrenOfTheParentInThePath() {

        final String parent = subResourceParentIdPath();

        for (int index = 0; index < CHILDREN; index++) {

            seedChildUnder(parent);
        }
        seedChildUnder(subResourceParentIdPath());

        requestClient().get()
            .uri(subResourcePath(parent) + "/count")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$")
            .isEqualTo(CHILDREN);
    }
}
