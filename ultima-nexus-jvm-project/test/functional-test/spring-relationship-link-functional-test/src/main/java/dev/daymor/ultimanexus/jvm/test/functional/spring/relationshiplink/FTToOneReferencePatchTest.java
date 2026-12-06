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
import org.springframework.http.MediaType;

/**
 * Functional test interface for patching the to-one parent of an entity served
 * without a DTO layer by naming another parent as an id reference, under both
 * RFC 7396 and RFC 6902.
 *
 * <p>
 * Each scenario reads the child back afterwards: a patch that kept the first
 * parent would still answer success.
 * </p>
 *
 * {@snippet :
 * class CrateFT implements FTToOneReferencePatchTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTToOneReferenceTest
 * @since  0.9.0
 */
public interface FTToOneReferencePatchTest extends FTSubResourceSupport {

    /** RFC 7396 JSON Merge Patch wire-format media type. */
    String REF_MERGE_PATCH_MEDIA = "application/merge-patch+json";

    /** RFC 6902 JSON Patch wire-format media type. */
    String REF_JSON_PATCH_MEDIA = "application/json-patch+json";

    /**
     * Returns whether the RFC 7396 strategy is served for this entity.
     *
     * @return {@code true} by default.
     */
    default boolean isReferenceMergePatchEnabled() {

        return true;
    }

    /**
     * Returns whether the RFC 6902 strategy is served for this entity.
     *
     * @return {@code true} by default.
     */
    default boolean isReferenceJsonPatchEnabled() {

        return true;
    }

    @Test
    @DisplayName("PATCH merge-patch naming another parent as {\"id\"} moves the child to that parent")
    default void shouldMoveChildToParentNamedByMergePatch() {

        if (!isReferenceMergePatchEnabled()) {

            return;
        }
        final String first = subResourceParentIdPath();
        final String second = subResourceParentIdPath();
        final String child = seedChildUnder(first);

        requestClient().patch()
            .uri(getBasePath() + '/' + child)
            .contentType(MediaType.parseMediaType(REF_MERGE_PATCH_MEDIA))
            .body("{\"" + subResourceParentField() + "\":{\"id\":\"" + second + "\"}}")
            .exchange()
            .expectStatus()
            .isOk();

        assertParentIs(child, second);
    }

    @Test
    @DisplayName("PATCH json-patch replacing the parent with {\"id\"} moves the child to that parent")
    default void shouldMoveChildToParentNamedByJsonPatch() {

        if (!isReferenceJsonPatchEnabled()) {

            return;
        }
        final String first = subResourceParentIdPath();
        final String second = subResourceParentIdPath();
        final String child = seedChildUnder(first);

        requestClient().patch()
            .uri(getBasePath() + '/' + child)
            .contentType(MediaType.parseMediaType(REF_JSON_PATCH_MEDIA))
            .body("[{\"op\":\"replace\",\"path\":\"/"
                + subResourceParentField()
                + "\",\"value\":{\"id\":\""
                + second
                + "\"}}]")
            .exchange()
            .expectStatus()
            .isOk();

        assertParentIs(child, second);
    }

    private void assertParentIs(final String child, final String parent) {

        requestClient().get()
            .uri(getBasePath() + '/' + child)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + subResourceParentField() + ".id")
            .isEqualTo(parent);
    }
}
