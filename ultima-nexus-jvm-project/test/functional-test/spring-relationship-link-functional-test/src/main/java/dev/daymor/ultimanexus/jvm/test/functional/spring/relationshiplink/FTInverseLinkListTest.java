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
 * Functional test interface for {@code GET {targets}/{targetId}/{owners}} — the
 * owners a target is linked to.
 *
 * <p>
 * The listing is read through its total under {@code ?total=true}. It is served
 * by the owner's input adapter, so it answers the framework's plain page on both
 * stacks, whatever page shape the owner's own collection answers.
 * </p>
 *
 * {@snippet :
 *
 * class TrackFT implements FTInverseLinkListTest {
 *     // the FTInverseLinkSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTInverseLinkSupport
 * @since  0.9.0
 */
public interface FTInverseLinkListTest extends FTInverseLinkSupport {

    /** Query flag asking a listing to report its total. */
    String LISTING_TOTAL_QUERY = "?total=true";

    /**
     * The listing's total under {@code ?total=true}. The owners listing is served
     * by the owner's input adapter rather than its controller, so it answers the
     * framework's plain page even where the entity's own collection answers a
     * hypermedia page.
     */
    String LISTING_TOTAL_PATH = "$.totalElementsOrNull";

    @Test
    @DisplayName("GET /{targets}/{targetId}/{owners} returns the owners linked to that target only")
    default void shouldListTheOwnersLinkedToTheTargetInThePath() {

        final String target = linkOwnersToFreshTarget();

        requestClient().get()
            .uri(inverseLinkPath(target) + LISTING_TOTAL_QUERY)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(LISTING_TOTAL_PATH)
            .isEqualTo(LINKED_OWNERS);
    }
}
