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
 * Functional test interface for {@code GET {targets}/{targetId}/{owners}/count}.
 *
 * {@snippet :
 * class TrackFT implements FTInverseLinkCountTest {
 *     // implement the FTInverseLinkSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTInverseLinkSupport
 * @since  0.9.0
 */
public interface FTInverseLinkCountTest extends FTInverseLinkSupport {

    @Test
    @DisplayName("GET /{targets}/{targetId}/{owners}/count counts the owners linked to that target only")
    default void shouldCountTheOwnersLinkedToTheTargetInThePath() {

        final String target = linkOwnersToFreshTarget();

        requestClient().get()
            .uri(inverseLinkPath(target) + "/count")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$")
            .isEqualTo(LINKED_OWNERS);
    }
}
