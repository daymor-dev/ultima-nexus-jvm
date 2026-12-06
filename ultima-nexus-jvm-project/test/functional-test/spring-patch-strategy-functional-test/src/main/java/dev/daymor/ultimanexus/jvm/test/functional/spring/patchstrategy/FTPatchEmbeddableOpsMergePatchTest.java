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
 * Whole-embeddable RFC 7396 Merge Patch operation: explicit-{@code null} clear.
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
public interface FTPatchEmbeddableOpsMergePatchTest extends FTPatchEmbeddableOpsBase {

    /**
     * Clears the whole embeddable through Merge Patch with an explicit
     * {@code null} and confirms every sub-field reads back cleared.
     */
    @Test
    @DisplayName("Merge Patch clears a whole embeddable with explicit null")
    default void shouldClearWholeEmbeddableUnderMergePatchExplicitNull() {

        final String idPath = createAndPersistEntityReturningIdPath();
        EmbeddablePatchBodies.establishSubFieldByMerge(this, idPath, getEmbeddableOpsField(),
            getEmbeddableOpsSubField(), SEEDED_SUB_VALUE);

        EmbeddablePatchBodies.assertSubFieldCleared(this, idPath, MERGE_PATCH_TYPE,
            EmbeddablePatchBodies.mergeNullField(getEmbeddableOpsField()), getEmbeddableOpsField(),
            getEmbeddableOpsSubField());
    }
}
