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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshippatch;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for the wholesale-replace PATCH a
 * {@code @Relationship(patchable = true)} collection exposes on the
 * owner's single-resource {@code PATCH /{ownerId}} endpoint.
 *
 * <p>
 * The framework routes a JSON Pointer targeting the whole relationship
 * collection ({@code /<rel>}) to a validate-then-swap applier. This
 * suite drives both wire formats and the documented contracts:
 * </p>
 * <ul>
 * <li>RFC 6902 {@code replace /<rel>} with an array of
 * resource-identifier objects swaps the collection wholesale,</li>
 * <li>RFC 6902 {@code remove /<rel>} clears it,</li>
 * <li>RFC 7396 {@code {"<rel>": [...]}} swaps it, {@code {"<rel>": null}}
 * clears it,</li>
 * <li>a non-array value (either format) is rejected with 400,</li>
 * <li>a resource-identifier object carrying any member beyond
 * {@code id} is rejected with 400,</li>
 * <li>a sub-path under the collection ({@code /<rel>/0}) is rejected
 * with 400,</li>
 * <li>an array referencing an unknown id is rejected with 400 and the
 * whole patch rolls back — the collection is left untouched.</li>
 * </ul>
 *
 * <p>
 * Post-state is asserted by {@link #countLinkedTargets(String)}, which
 * reads the persisted collection size directly.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTRelationshipPatchTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/companies";
 *     }
 *
 *     @Override
 *     public String seedPatchableOwnerWithLinks() {
 *
 *         // persist a company linked to two tags, return its id
 *         return ownerId.toString();
 *     }
 *     // ... the remaining hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTRelationshipPatchTest extends FTTestBase {

    /** RFC 6902 JSON Patch wire-format media type. */
    MediaType JSON_PATCH_TYPE = MediaType.parseMediaType("application/json-patch+json");

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    MediaType MERGE_PATCH_TYPE = MediaType.parseMediaType("application/merge-patch+json");

    /** RFC 6902 operation member name. */
    String OP_KEY = "op";

    /** RFC 6902 path member name. */
    String PATH_KEY = "path";

    /** RFC 6902 value member name. */
    String VALUE_KEY = "value";

    /** Resource-identifier object member name. */
    String ID_KEY = "id";

    /** RFC 6902 replace operation. */
    String OP_REPLACE = "replace";

    /** RFC 6902 remove operation. */
    String OP_REMOVE = "remove";

    /** Number of targets the owner is seeded linked to. */
    int SEEDED_LINK_COUNT = 2;

    /** HTTP 200 status for an accepted patch. */
    int HTTP_OK = 200;

    /** HTTP 400 status for a rejected patch. */
    int HTTP_BAD_REQUEST = 400;

    /** Reusable invalid (non-array) value used by the rejection cases. */
    String NOT_AN_ARRAY = "not-an-array";

    /** A member name beyond {@code id} that makes a resource-identifier object invalid. */
    String EXTRA_MEMBER = "extra";

    /**
     * Persists an owner linked to {@link #SEEDED_LINK_COUNT} targets
     * and returns its id as a path segment.
     *
     * @return The owner's id path segment.
     */
    String seedPatchableOwnerWithLinks();

    /**
     * Returns the ids of the targets the owner is currently linked to,
     * in seeded order.
     *
     * @return The currently-linked target ids.
     */
    List<String> currentlyLinkedTargetIds();

    /**
     * Persists a fresh, unlinked target and returns its id — the
     * replacement the wholesale-replace swaps the collection to.
     *
     * @return The unlinked target's id.
     */
    String unlinkedTargetId();

    /**
     * Returns the JSON Pointer to the whole relationship collection
     * (for example {@code "/tags"}).
     *
     * @return The relationship pointer.
     */
    String patchRelationshipPointer();

    /**
     * Returns the relationship field name used as the Merge Patch key
     * (for example {@code "tags"}).
     *
     * @return The relationship field name.
     */
    String mergePatchRelationshipField();

    /**
     * Returns the number of targets currently linked to the owner,
     * read from the persisted collection.
     *
     * @param  ownerId the owner id path segment
     * @return         the persisted link count
     */
    long countLinkedTargets(String ownerId);

    private void patchExpectingStatus(
        final String ownerId, final MediaType contentType, final Object body, final int status) {

        final HttpTestClient client = requestClient();
        client.patch()
            .uri(getBasePath() + "/" + ownerId)
            .contentType(contentType)
            .body(body)
            .exchange()
            .expectStatus()
            .isEqualTo(status);
    }

    private List<Map<String, Object>> idArray(final List<String> ids) {

        return ids.stream().map(id -> Map.<String, Object>of(ID_KEY, id)).toList();
    }

    private List<Map<String, Object>> replaceOp(final Object value) {

        return List.of(Map.of(OP_KEY, OP_REPLACE, PATH_KEY, patchRelationshipPointer(), VALUE_KEY, value));
    }

    @Test
    @DisplayName("JSON Patch replace /<rel> swaps the relationship collection wholesale")
    default void shouldReplaceCollectionUnderJsonPatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE, replaceOp(idArray(List.of(unlinkedTargetId()))), HTTP_OK);

        assertThat(countLinkedTargets(ownerId)).isEqualTo(1L);
    }

    @Test
    @DisplayName("JSON Patch remove /<rel> clears the relationship collection")
    default void shouldClearCollectionUnderJsonPatchRemove() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE,
            List.of(Map.of(OP_KEY, OP_REMOVE, PATH_KEY, patchRelationshipPointer())), HTTP_OK);

        assertThat(countLinkedTargets(ownerId)).isZero();
    }

    @Test
    @DisplayName("Merge Patch {\"<rel>\": [...]} swaps the relationship collection wholesale")
    default void shouldReplaceCollectionUnderMergePatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, MERGE_PATCH_TYPE,
            Map.of(mergePatchRelationshipField(), idArray(List.of(unlinkedTargetId()))), HTTP_OK);

        assertThat(countLinkedTargets(ownerId)).isEqualTo(1L);
    }

    @Test
    @DisplayName("Merge Patch {\"<rel>\": null} clears the relationship collection")
    default void shouldClearCollectionUnderMergePatchNull() {

        final String ownerId = seedPatchableOwnerWithLinks();
        final Map<String, Object> body = new HashMap<>();
        body.put(mergePatchRelationshipField(), null);

        patchExpectingStatus(ownerId, MERGE_PATCH_TYPE, body, HTTP_OK);

        assertThat(countLinkedTargets(ownerId)).isZero();
    }

    @Test
    @DisplayName("JSON Patch with a non-array value is rejected with 400")
    default void shouldRejectNonArrayValueUnderJsonPatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE, replaceOp(NOT_AN_ARRAY), HTTP_BAD_REQUEST);
    }

    @Test
    @DisplayName("Merge Patch with a non-array value is rejected with 400")
    default void shouldRejectNonArrayValueUnderMergePatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, MERGE_PATCH_TYPE, Map.of(mergePatchRelationshipField(), NOT_AN_ARRAY),
            HTTP_BAD_REQUEST);
    }

    @Test
    @DisplayName("JSON Patch with a resource-identifier object carrying a member beyond id is rejected with 400")
    default void shouldRejectNestedObjectBeyondIdUnderJsonPatch() {

        final String ownerId = seedPatchableOwnerWithLinks();
        final Map<String, Object> idPlusExtra = Map.of(ID_KEY, currentlyLinkedTargetIds().get(0), EXTRA_MEMBER, "X");

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE, replaceOp(List.of(idPlusExtra)), HTTP_BAD_REQUEST);
    }

    @Test
    @DisplayName("JSON Patch with a sub-path under the relationship collection is rejected with 400")
    default void shouldRejectSubPathUnderJsonPatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE, List.of(Map.of(OP_KEY, OP_REPLACE, PATH_KEY,
            patchRelationshipPointer() + "/0", VALUE_KEY, Map.of(ID_KEY, unlinkedTargetId()))), HTTP_BAD_REQUEST);
    }

    @Test
    @DisplayName("JSON Patch referencing an unknown id is rejected with 400 and the whole patch rolls back")
    default void shouldRollBackWholePatchWhenAnyIdMissingUnderJsonPatch() {

        final String ownerId = seedPatchableOwnerWithLinks();

        patchExpectingStatus(ownerId, JSON_PATCH_TYPE,
            replaceOp(idArray(List.of("00000000-0000-0000-0000-000000000000"))), HTTP_BAD_REQUEST);

        assertThat(countLinkedTargets(ownerId)).isEqualTo((long) SEEDED_LINK_COUNT);
    }
}
