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
 * Functional test interface for {@code GET {parents}/{parentId}/{children}} —
 * one parent's children, correlated by the key the child holds.
 *
 * {@snippet :
 * class BookFT implements FTSubResourceListTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceSupport
 * @since  0.9.0
 */
public interface FTSubResourceListTest extends FTSubResourceSupport {

    @Test
    @DisplayName("GET /{parents}/{parentId}/{children} returns that parent's children and no other parent's")
    default void shouldListOnlyTheChildrenOfTheParentInThePath() {

        final String parent = subResourceParentIdPath();
        final String other = subResourceParentIdPath();
        final String child = seedChildUnder(parent);
        seedChildUnder(other);

        // Asserted on both halves: an endpoint answering every row, or no row, would satisfy either alone.
        requestClient().get()
            .uri(subResourcePath(parent))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.content.length()")
            .isEqualTo(1)
            .jsonPath("$.content[0].id")
            .isEqualTo(child);
    }
}
