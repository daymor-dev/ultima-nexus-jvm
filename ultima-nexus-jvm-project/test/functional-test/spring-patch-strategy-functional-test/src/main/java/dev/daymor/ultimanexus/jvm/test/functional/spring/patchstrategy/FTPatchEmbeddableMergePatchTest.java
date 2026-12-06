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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for an RFC 7396 JSON Merge Patch deep-merging a
 * scalar sub-field of an embeddable.
 *
 * <p>
 * The generator mixes this suite in only for an entity that carries a
 * patchable embeddable field and serves the Merge Patch strategy. A
 * non-null enum the minimal seed leaves unset would fail the whole-entity
 * rebuild an embeddable merge triggers, so an entity that also carries an
 * enum supplies it through {@link #getRequiredEnumPointer()}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTPatchEmbeddableMergePatchTest extends FTTestBase {

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the RFC 6901 JSON pointer to a scalar sub-field of the
     * embeddable (for example {@code /address/city}).
     *
     * @return The embeddable sub-field pointer.
     */
    String getEmbeddableSubPointer();

    /**
     * Returns the JSON path reading the embeddable sub-field on the GET
     * response (for example {@code $.address.city}).
     *
     * @return The embeddable sub-field JSON path.
     */
    String getEmbeddableSubJsonPath();

    /**
     * Returns a replacement value for the embeddable sub-field.
     *
     * @return The embeddable sub-field replacement value.
     */
    String getEmbeddableSubPatchedValue();

    /**
     * Returns the pointer to an enum field the seed leaves unset, or an
     * empty string when the entity has none.
     *
     * @return The required enum pointer, or {@code ""}.
     */
    default String getRequiredEnumPointer() {

        return "";
    }

    /**
     * Returns a valid constant for {@link #getRequiredEnumPointer()}.
     *
     * @return The enum constant name, or {@code ""}.
     */
    default String getRequiredEnumValue() {

        return "";
    }

    /**
     * Deep-merges a scalar sub-field of the embeddable through Merge Patch
     * and confirms only that sub-field changed on the read.
     */
    @Test
    @DisplayName("Merge Patch deep-merges an embeddable sub-field")
    default void shouldDeepMergeEmbeddableSubFieldUnderMergePatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        if (!getRequiredEnumPointer().isEmpty()) {

            ScalarPatchDriver.patchExpectingOk(this, idPath, ScalarPatchDriver.MERGE_PATCH_TYPE,
                ScalarPatchDriver.mergeField(getRequiredEnumPointer().substring(1), getRequiredEnumValue()));
        }
        final int lastSlash = getEmbeddableSubPointer().lastIndexOf('/');
        final String embeddedField = getEmbeddableSubPointer().substring(1, lastSlash);
        final String subField = getEmbeddableSubPointer().substring(lastSlash + 1);

        ScalarPatchDriver.patchExpectingOk(this, idPath, ScalarPatchDriver.MERGE_PATCH_TYPE,
            "{\""
                + embeddedField
                + "\":"
                + ScalarPatchDriver.mergeField(subField, getEmbeddableSubPatchedValue())
                + "}");

        ScalarPatchDriver.assertJsonPathEquals(this, idPath, getEmbeddableSubJsonPath(),
            getEmbeddableSubPatchedValue());
    }
}
