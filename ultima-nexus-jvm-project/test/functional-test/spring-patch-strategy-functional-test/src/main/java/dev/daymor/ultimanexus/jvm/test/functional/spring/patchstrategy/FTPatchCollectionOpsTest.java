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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the RFC 6902 JSON Patch and RFC 7396
 * Merge Patch operation matrix on an ordered {@code List<String>}
 * {@code @ElementCollection} scalar collection field. The unordered
 * {@code Set<String>} cases live in {@link FTPatchSetOpsTest}.
 *
 * <p>
 * The minimal seed leaves the collections empty, so each list test
 * first populates the collection wholesale, then exercises one
 * operation and reads the result back through {@code GET /{id}}. List
 * coverage: append at the {@code /-} marker, replace at an index,
 * remove at an index, wholesale replace, and RFC 6901 strict-pointer
 * rejections (leading-zero, negative, mixed digit-letter, append-marker
 * on remove). The generator mixes this suite in only for an entity
 * that carries an ordered list collection field. The
 * wire-body builders live in {@link CollectionPatchBodies} and the HTTP
 * drivers in {@link CollectionPatchDriver}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @see    CollectionPatchBodies
 * @see    CollectionPatchDriver
 * @since  0.9.0
 */
public interface FTPatchCollectionOpsTest extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** First seeded element shared by the list and set populate steps. */
    String ELEMENT_ALPHA = "alpha";

    /** Second seeded element. */
    String ELEMENT_BRAVO = "bravo";

    /** Third seeded element. */
    String ELEMENT_CHARLIE = "charlie";

    /** Replacement / appended element used by the mutation steps. */
    String ELEMENT_DELTA = "delta";

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the ordered {@code List<String>} field name (for
     * example {@code aliases}).
     *
     * @return The list field name.
     */
    String getListField();

    private String seedListAndReturnId() {

        final String idPath = createAndPersistEntityReturningIdPath();
        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, CollectionPatchBodies
            .addWholeArray(getListField(), List.of(ELEMENT_ALPHA, ELEMENT_BRAVO, ELEMENT_CHARLIE)));
        return idPath;
    }

    /**
     * Appends an element to the ordered list at the RFC 6901
     * {@code /-} marker and confirms it lands at the tail.
     */
    @Test
    @DisplayName("JSON Patch appends to an ordered list at the '-' marker")
    default void shouldAppendToListAtDashMarkerUnderJsonPatch() {

        final String idPath = seedListAndReturnId();

        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            CollectionPatchBodies.addElement(getListField(), "-", ELEMENT_DELTA));

        CollectionPatchDriver.assertCollectionEquals(this, getListField(),
            List.of(ELEMENT_ALPHA, ELEMENT_BRAVO, ELEMENT_CHARLIE, ELEMENT_DELTA), true);
    }

    /**
     * Replaces an element of the ordered list at an index and
     * confirms the position is preserved.
     */
    @Test
    @DisplayName("JSON Patch replaces an ordered list element at an index")
    default void shouldReplaceListElementAtIndexUnderJsonPatch() {

        final String idPath = seedListAndReturnId();

        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            CollectionPatchBodies.replaceElement(getListField(), "1", ELEMENT_DELTA));

        CollectionPatchDriver.assertCollectionEquals(this, getListField(),
            List.of(ELEMENT_ALPHA, ELEMENT_DELTA, ELEMENT_CHARLIE), true);
    }

    /**
     * Removes an element of the ordered list at an index and confirms
     * the remaining elements shift down.
     */
    @Test
    @DisplayName("JSON Patch removes an ordered list element at an index")
    default void shouldRemoveListElementAtIndexUnderJsonPatch() {

        final String idPath = seedListAndReturnId();

        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            CollectionPatchBodies.removeElement(getListField(), "1"));

        CollectionPatchDriver.assertCollectionEquals(this, getListField(), List.of(ELEMENT_ALPHA, ELEMENT_CHARLIE),
            true);
    }

    /**
     * Replaces the entire ordered list wholesale and confirms the new
     * contents.
     */
    @Test
    @DisplayName("JSON Patch replaces an ordered list wholesale")
    default void shouldReplaceWholeListUnderJsonPatch() {

        final String idPath = seedListAndReturnId();

        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            CollectionPatchBodies.replaceWholeArray(getListField(), List.of(ELEMENT_DELTA, ELEMENT_ALPHA)));

        CollectionPatchDriver.assertCollectionEquals(this, getListField(), List.of(ELEMENT_DELTA, ELEMENT_ALPHA), true);
    }

    /**
     * Removes the entire ordered list and confirms it reads back empty
     * or absent.
     */
    @Test
    @DisplayName("JSON Patch removes an ordered list wholesale")
    default void shouldRemoveWholeListUnderJsonPatch() {

        final String idPath = seedListAndReturnId();

        CollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            CollectionPatchBodies.removeWholeArray(getListField()));

        CollectionPatchDriver.assertCollectionNullOrEmpty(this, getListField());
    }

    /**
     * Rejects every malformed RFC 6901 list index — leading-zero,
     * negative, mixed digit-letter, and the {@code /-} append marker
     * on a remove (which has no element to remove).
     */
    @Test
    @DisplayName("JSON Patch rejects malformed RFC 6901 list indices")
    default void shouldRejectMalformedListIndicesUnderJsonPatch() {

        final String idPath = seedListAndReturnId();
        final String field = getListField();

        CollectionPatchDriver.assertAllPatchesRejected(this, idPath, JSON_PATCH_TYPE,
            List.of(CollectionPatchBodies.removeElement(field, "00"), CollectionPatchBodies.removeElement(field, "-1"),
                CollectionPatchBodies.removeElement(field, "1A"), CollectionPatchBodies.removeElement(field, "-")));
    }
}
