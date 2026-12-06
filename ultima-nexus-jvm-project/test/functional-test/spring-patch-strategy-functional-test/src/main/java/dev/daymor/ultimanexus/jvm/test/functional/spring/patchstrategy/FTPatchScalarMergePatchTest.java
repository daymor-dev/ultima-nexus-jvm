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
 * Functional test interface for an RFC 7396 JSON Merge Patch on the scalar
 * {@code String} field of a patchable entity.
 *
 * <p>
 * The generator mixes this suite in only for an entity that serves the
 * Merge Patch strategy, so no test here depends on a runtime condition.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTPatchScalarMergePatchTest extends FTTestBase {

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the RFC 6901 JSON pointer to the scalar {@code String}
     * field (for example {@code /name}).
     *
     * @return The scalar field pointer.
     */
    String getScalarPointer();

    /**
     * Returns the JSON path reading the scalar field on the GET
     * response (for example {@code $.name}).
     *
     * @return The scalar field JSON path.
     */
    String getScalarJsonPath();

    /**
     * Returns a replacement value for the scalar field.
     *
     * @return The scalar replacement value.
     */
    String getScalarPatchedValue();

    /**
     * Replaces the scalar field via Merge Patch and confirms the read.
     */
    @Test
    @DisplayName("Merge Patch replace on a scalar field updates it")
    default void shouldReplaceScalarFieldUnderMergePatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        ScalarPatchDriver.patchExpectingOk(this, idPath, ScalarPatchDriver.MERGE_PATCH_TYPE,
            ScalarPatchDriver.mergeField(getScalarPointer().substring(1), getScalarPatchedValue()));

        ScalarPatchDriver.assertJsonPathEquals(this, idPath, getScalarJsonPath(), getScalarPatchedValue());
    }
}
