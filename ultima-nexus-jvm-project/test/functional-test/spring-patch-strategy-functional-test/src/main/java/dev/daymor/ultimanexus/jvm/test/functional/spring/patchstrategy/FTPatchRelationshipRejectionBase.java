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

package dev.daymor.ultimanexus.jvm.test.functional.spring.patchstrategy;

import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Template methods and the rejection driver shared by
 * {@link FTPatchRelationshipRejectionJsonPatchTest} and
 * {@link FTPatchRelationshipRejectionMergePatchTest}, which assert that a relationship collection
 * cannot be mutated through the entity PATCH body — relationship
 * changes are made through the dedicated sub-resource link endpoints,
 * so both an RFC 6902 JSON Patch op and an RFC 7396 Merge Patch field
 * targeting the relationship are rejected with HTTP 400.
 *
 * <p>
 * The generator mixes in the suite of each served strategy only when
 * the entity carries a relationship collection.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTPatchRelationshipRejectionBase extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** HTTP 400 status returned by a rejected relationship patch. */
    int HTTP_BAD_REQUEST = 400;

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the relationship collection field name (for example
     * {@code tags}).
     *
     * @return The relationship field name.
     */
    String getRelationshipRejectionField();

    /**
     * Sends a patch that targets the relationship collection and asserts it is rejected with HTTP 400.
     *
     * @param idPath    the seeded entity's id path segment
     * @param mediaType the patch media type
     * @param body      the patch body
     */
    default void assertPatchRejected(final String idPath, final String mediaType, final String body) {

        requestClient().patch()
            .uri(getBasePath() + "/" + idPath)
            .contentType(MediaType.parseMediaType(mediaType))
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(HTTP_BAD_REQUEST);
    }
}
