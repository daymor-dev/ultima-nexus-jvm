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
 * The RFC 7396 Merge Patch operations on a nested {@code List<String>} element-collection: wholesale replace and
 * explicit-{@code null} clear.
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
public interface FTPatchNestedCollectionOpsMergePatchTest extends FTPatchNestedCollectionOpsBase {

    private String seedNestedListAndReturnId() {

        final String idPath = createAndPersistEntityReturningIdPath();
        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, MERGE_PATCH_TYPE, NestedCollectionPatchBodies
            .mergeWholeList(getNestedEmbeddableField(), getNestedListField(), List.of(ELEMENT_ALPHA, ELEMENT_BRAVO)));
        return idPath;
    }

    /**
     * Replaces the whole nested list wholesale through Merge Patch.
     */
    @Test
    @DisplayName("Merge Patch replaces a nested element-collection wholesale")
    default void shouldReplaceWholeNestedListUnderMergePatch() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, MERGE_PATCH_TYPE, NestedCollectionPatchBodies
            .mergeWholeList(getNestedEmbeddableField(), getNestedListField(), List.of(ELEMENT_DELTA, ELEMENT_ALPHA)));

        NestedCollectionPatchDriver.assertNestedListEquals(this, getNestedEmbeddableField(), getNestedListField(),
            List.of(ELEMENT_DELTA, ELEMENT_ALPHA));
    }

    /**
     * Clears the nested list through Merge Patch with an explicit
     * {@code null}.
     */
    @Test
    @DisplayName("Merge Patch clears a nested element-collection with explicit null")
    default void shouldClearNestedListUnderMergePatchExplicitNull() {

        final String idPath = seedNestedListAndReturnId();

        NestedCollectionPatchDriver.patchExpectingOk(this, idPath, MERGE_PATCH_TYPE,
            NestedCollectionPatchBodies.mergeNullList(getNestedEmbeddableField(), getNestedListField()));

        NestedCollectionPatchDriver.assertNestedListNullOrEmpty(this, getNestedEmbeddableField(), getNestedListField());
    }
}
