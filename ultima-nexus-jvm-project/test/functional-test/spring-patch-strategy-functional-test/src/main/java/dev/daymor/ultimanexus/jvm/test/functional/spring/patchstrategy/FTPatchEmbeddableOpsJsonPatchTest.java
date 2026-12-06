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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Whole-embeddable RFC 6902 JSON Patch operations: wholesale {@code replace} and sub-field {@code remove}.
 *
 * <p>
 * The generator mixes this suite in only when the entity serves the strategy and carries an embeddable with a
 * scalar {@code String} sub-field.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchEmbeddableOpsBase
 * @since  0.9.0
 */
public interface FTPatchEmbeddableOpsJsonPatchTest extends FTPatchEmbeddableOpsBase {

    /**
     * Replaces the whole embeddable wholesale through JSON Patch and
     * confirms the lone sub-field landed.
     */
    @Test
    @DisplayName("JSON Patch replaces a whole embeddable wholesale")
    default void shouldReplaceWholeEmbeddableUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        EmbeddablePatchBodies.assertSubFieldEquals(this, idPath, JSON_PATCH_TYPE, EmbeddablePatchBodies
            .jsonReplaceWhole(getEmbeddableOpsField(), getEmbeddableOpsSubField(), REPLACED_SUB_VALUE),
            getEmbeddableOpsSubJsonPath(), REPLACED_SUB_VALUE);
    }

    /**
     * Removes a sub-field of the embeddable through JSON Patch and
     * confirms the sub-field reads back absent.
     */
    @Test
    @DisplayName("JSON Patch removes an embeddable sub-field")
    default void shouldRemoveEmbeddableSubFieldUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        EmbeddablePatchBodies.establishSubField(this, idPath, getEmbeddableOpsField(), getEmbeddableOpsSubField(),
            SEEDED_SUB_VALUE);

        EmbeddablePatchBodies.assertSubFieldCleared(this, idPath, JSON_PATCH_TYPE,
            EmbeddablePatchBodies.jsonRemoveSubField(getEmbeddableOpsField(), getEmbeddableOpsSubField()),
            getEmbeddableOpsField(), getEmbeddableOpsSubField());
    }
}
