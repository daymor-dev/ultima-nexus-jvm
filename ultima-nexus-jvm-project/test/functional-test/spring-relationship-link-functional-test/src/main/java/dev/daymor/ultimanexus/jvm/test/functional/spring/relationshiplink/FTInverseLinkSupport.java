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

import java.util.List;

/**
 * The hooks shared by the suites exercising a many-to-many read declared on the
 * inverse side — the owners linked to one target, served under the target's
 * path as {@code {targets}/{targetId}/{owners}}.
 *
 * <p>
 * Links are made through the owner's own link endpoint, the same
 * {@code PUT} a client uses, so the suites read back exactly what the join
 * table holds.
 * </p>
 *
 * {@snippet :
 * class TrackFT implements FTInverseLinkListTest {
 *
 *     public String inverseLinkTargetBasePath() {
 *
 *         return "/api/tags";
 *     }
 *     // plus the FTRelationshipLinkTest seeding hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTInverseLinkListTest
 * @see    FTInverseLinkCountTest
 * @since  0.9.0
 */
public interface FTInverseLinkSupport extends FTRelationshipLinkTest {

    /** How many owners the scenarios link to the target under test. */
    int LINKED_OWNERS = 2;

    /**
     * Returns the target collection's path, below the API prefix.
     *
     * @return the target base path, for example {@code /api/tags}.
     */
    String inverseLinkTargetBasePath();

    /**
     * Returns the owners linked to one target.
     *
     * @param  targetId the target's id.
     * @return          the inverse read's path.
     */
    default String inverseLinkPath(final String targetId) {

        return inverseLinkTargetBasePath() + '/' + targetId + getBasePath().substring(getBasePath().lastIndexOf('/'));
    }

    /**
     * Links {@link #LINKED_OWNERS} fresh owners to a fresh target, and one more
     * owner to a different target, and returns the first target's id.
     *
     * @return the target the linked owners share.
     */
    default String linkOwnersToFreshTarget() {

        final String target = linkTargetIdPath();

        for (final String owner: List.of(linkOwnerIdPath(), linkOwnerIdPath())) {

            link(owner, target);
        }
        link(linkOwnerIdPath(), linkTargetIdPath());
        return target;
    }

    private void link(final String owner, final String target) {

        requestClient().put()
            .uri(getBasePath() + '/' + owner + '/' + linkRelationshipSegment() + '/' + target)
            .exchange()
            .expectStatus()
            .isNoContent();
    }
}
