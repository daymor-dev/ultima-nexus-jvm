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
 * Functional test interface for the RFC 7396 Merge Patch and RFC 6902 JSON
 * Patch operations on an unordered {@code Set<String>}
 * {@code @ElementCollection} field: wholesale replace, explicit-null clear,
 * the non-array rejection and the indexed-op rejection a set requires.
 *
 * <p>
 * The generator mixes this suite in only for an entity that carries an
 * unordered set collection field. The wire-body builders live in
 * {@link CollectionPatchBodies} and the HTTP drivers in
 * {@link CollectionPatchDriver}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchCollectionOpsTest
 * @since  0.9.0
 */
public interface FTPatchSetOpsTest extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String SET_JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    String SET_MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** First seeded set element. */
    String SET_ELEMENT_ALPHA = "alpha";

    /** Second seeded set element. */
    String SET_ELEMENT_BRAVO = "bravo";

    /** Element used by the indexed-op rejection. */
    String SET_ELEMENT_DELTA = "delta";

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the unordered {@code Set<String>} field name (for example
     * {@code categories}).
     *
     * @return The set field name.
     */
    String getSetField();

    /**
     * Replaces an unordered set wholesale through Merge Patch and
     * confirms the new contents regardless of order.
     */
    @Test
    @DisplayName("Merge Patch replaces an unordered set wholesale")
    default void shouldReplaceWholeSetUnderMergePatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        CollectionPatchDriver.patchExpectingOk(this, idPath, SET_MERGE_PATCH_TYPE,
            CollectionPatchBodies.mergeWholeArray(getSetField(), List.of(SET_ELEMENT_ALPHA, SET_ELEMENT_BRAVO)));

        CollectionPatchDriver.assertCollectionEquals(this, getSetField(), List.of(SET_ELEMENT_ALPHA, SET_ELEMENT_BRAVO),
            false);
    }

    /**
     * Rejects an indexed JSON Patch operation on an unordered set —
     * an element index is meaningless for a {@code Set}.
     */
    @Test
    @DisplayName("JSON Patch rejects an indexed op on an unordered set")
    default void shouldRejectIndexedOpOnSetUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        CollectionPatchDriver.assertPatchRejected(this, idPath, SET_JSON_PATCH_TYPE,
            CollectionPatchBodies.addElement(getSetField(), "0", SET_ELEMENT_DELTA));
    }

    /**
     * Clears an unordered set through Merge Patch with an explicit
     * {@code null} and confirms it reads back empty.
     */
    @Test
    @DisplayName("Merge Patch clears an unordered set with explicit null")
    default void shouldClearSetUnderMergePatchExplicitNull() {

        final String idPath = createAndPersistEntityReturningIdPath();
        CollectionPatchDriver.patchExpectingOk(this, idPath, SET_MERGE_PATCH_TYPE,
            CollectionPatchBodies.mergeWholeArray(getSetField(), List.of(SET_ELEMENT_ALPHA, SET_ELEMENT_BRAVO)));

        CollectionPatchDriver.patchExpectingOk(this, idPath, SET_MERGE_PATCH_TYPE,
            CollectionPatchBodies.mergeNullField(getSetField()));

        CollectionPatchDriver.assertCollectionNullOrEmpty(this, getSetField());
    }

    /**
     * Rejects a non-array value on an unordered-set Merge Patch.
     */
    @Test
    @DisplayName("Merge Patch rejects a non-array value on an unordered set")
    default void shouldRejectNonArrayValueOnSetUnderMergePatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        CollectionPatchDriver.assertPatchRejected(this, idPath, SET_MERGE_PATCH_TYPE,
            CollectionPatchBodies.mergeScalarField(getSetField(), SET_ELEMENT_DELTA));
    }
}
