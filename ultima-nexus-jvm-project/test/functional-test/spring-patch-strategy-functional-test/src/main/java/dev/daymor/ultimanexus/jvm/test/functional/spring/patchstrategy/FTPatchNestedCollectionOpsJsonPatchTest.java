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

/**
 * The RFC 6902 JSON Patch operations on a nested {@code List<String>} element-collection: append at the {@code /-}
 * marker, insert, indexed replace and remove, wholesale replace and remove, and the two RFC rejections a nested scalar
 * list requires.
 *
 * <p>
 * The minimal seed leaves the nested list empty, so each test first populates it wholesale through the
 * strategy under test. The generator mixes this suite in only when the entity serves the strategy and carries
 * an embeddable with a nested {@code List<String>} element-collection.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchNestedCollectionOpsBase
 * @since  0.9.0
 */
public interface FTPatchNestedCollectionOpsJsonPatchTest extends FTPatchNestedCollectionOpsBase {

    private String seedNestedListAndReturnId() {

        final String idPath = createAndPersistEntityReturningIdPath();
        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, NestedCollectionPatchBodies
            .addWholeList(getNestedEmbeddableField(), getNestedListField(), List.of(ELEMENT_ALPHA, ELEMENT_BRAVO)));
        return idPath;
    }

    /**
     * Appends to the nested list at the {@code /-} marker.
     */
    @Test
    @DisplayName("JSON Patch appends to a nested element-collection at the '-' marker")
    default void shouldAppendToNestedListAtDashMarkerUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, NestedCollectionPatchBodies
            .addElement(getNestedEmbeddableField(), getNestedListField(), "-", ELEMENT_DELTA));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_ALPHA, ELEMENT_BRAVO, ELEMENT_DELTA));
    }

    /**
     * Inserts at index {@code 0} of the nested list.
     */
    @Test
    @DisplayName("JSON Patch inserts at the head of a nested element-collection")
    default void shouldInsertAtHeadOfNestedListUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, NestedCollectionPatchBodies
            .addElement(getNestedEmbeddableField(), getNestedListField(), "0", ELEMENT_DELTA));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_DELTA, ELEMENT_ALPHA, ELEMENT_BRAVO));
    }

    /**
     * Replaces a nested list element at an index.
     */
    @Test
    @DisplayName("JSON Patch replaces a nested element-collection element at an index")
    default void shouldReplaceNestedListElementAtIndexUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, NestedCollectionPatchBodies
            .replaceElement(getNestedEmbeddableField(), getNestedListField(), "0", ELEMENT_DELTA));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_DELTA, ELEMENT_BRAVO));
    }

    /**
     * Removes a nested list element at an index.
     */
    @Test
    @DisplayName("JSON Patch removes a nested element-collection element at an index")
    default void shouldRemoveNestedListElementAtIndexUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            NestedCollectionPatchBodies.removeElement(getNestedEmbeddableField(), getNestedListField(), "0"));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_BRAVO));
    }

    /**
     * Replaces the whole nested list wholesale.
     */
    @Test
    @DisplayName("JSON Patch replaces a nested element-collection wholesale")
    default void shouldReplaceWholeNestedListUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE, NestedCollectionPatchBodies
            .replaceWholeList(getNestedEmbeddableField(), getNestedListField(), List.of(ELEMENT_DELTA, ELEMENT_ALPHA)));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_DELTA, ELEMENT_ALPHA));
    }

    /**
     * Removes the whole nested list wholesale.
     */
    @Test
    @DisplayName("JSON Patch removes a nested element-collection wholesale")
    default void shouldRemoveWholeNestedListUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, JSON_PATCH_TYPE,
            NestedCollectionPatchBodies.removeWholeList(getNestedEmbeddableField(), getNestedListField()));

        NestedCollectionPatchDriver.assertNestedListNullOrEmpty(this, getNestedEmbeddableField(), getNestedListField());
    }

    /**
     * Rejects a sub-path under a scalar element of the nested list and
     * a non-array value on a wholesale replace.
     */
    @Test
    @DisplayName("JSON Patch rejects malformed nested element-collection operations")
    default void shouldRejectMalformedNestedListOperationsUnderJsonPatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.assertAllPatchesRejected(this, idPath, JSON_PATCH_TYPE, List.of(
            NestedCollectionPatchBodies.replaceScalarSubPath(getNestedEmbeddableField(), getNestedListField()),
            NestedCollectionPatchBodies.replaceWholeListWithScalar(getNestedEmbeddableField(), getNestedListField())));
    }
}
