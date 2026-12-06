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
 * Functional test interface for the RFC 6902 JSON Patch {@code move}
 * and {@code copy} operations between a top-level scalar {@code String}
 * field and a scalar sub-field of an embeddable.
 *
 * <p>
 * Each test seeds one entity, drives a single PATCH through
 * {@code PATCH /{id}} with the JSON Patch {@code Content-Type}, then
 * reads the entity back through {@code GET /{id}} and asserts both
 * endpoints of the operation. {@code copy} duplicates the scalar into
 * the embeddable sub-field, leaving the scalar in place. {@code move}
 * relocates the (previously populated) embeddable sub-field into the
 * scalar, emptying the sub-field — the move direction empties the
 * nullable embeddable sub-field rather than the scalar, so a non-null
 * scalar column is never left unset. The generator mixes this
 * suite in only when the entity carries both a plain {@code String}
 * field and an embeddable with a scalar {@code String} sub-field. The wire-body builders and HTTP
 * drivers live in {@link MoveCopyPatchBodies}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @see    MoveCopyPatchBodies
 * @since  0.9.0
 */
public interface FTPatchMoveCopyOpsTest extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** Value established on the scalar before the copy case duplicates it. */
    String SEED_SCALAR_VALUE = "Scalar value to duplicate";

    /** Value seeded into the embeddable sub-field before the move case relocates it. */
    String SEED_SUB_VALUE = "Sub field value to relocate";

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the RFC 6901 JSON pointer to the top-level scalar
     * {@code String} field (for example {@code /name}).
     *
     * @return The scalar field pointer.
     */
    String getMoveCopyScalarPointer();

    /**
     * Returns the JSON path reading the scalar field on the GET
     * response (for example {@code $.name}).
     *
     * @return The scalar field JSON path.
     */
    String getMoveCopyScalarJsonPath();

    /**
     * Returns the RFC 6901 JSON pointer to the embeddable scalar
     * sub-field (for example {@code /address/city}).
     *
     * @return The embeddable sub-field pointer.
     */
    String getMoveCopyEmbeddedPointer();

    /**
     * Returns the JSON path reading the embeddable sub-field on the GET
     * response (for example {@code $.address.city}).
     *
     * @return The embeddable sub-field JSON path.
     */
    String getMoveCopyEmbeddedJsonPath();

    /**
     * Copies the scalar field into the embeddable sub-field and
     * confirms both the source survives and the target now holds the
     * copied value.
     */
    @Test
    @DisplayName("JSON Patch copies a scalar into an embeddable sub-field")
    default void shouldCopyScalarIntoEmbeddableSubFieldUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        MoveCopyPatchBodies.establishValue(this, idPath, getMoveCopyScalarPointer(), SEED_SCALAR_VALUE);

        MoveCopyPatchBodies.assertCopyDuplicatesScalar(this, idPath,
            MoveCopyPatchBodies.copy(getMoveCopyScalarPointer(), getMoveCopyEmbeddedPointer()),
            getMoveCopyScalarJsonPath(), getMoveCopyEmbeddedJsonPath(), SEED_SCALAR_VALUE);
    }

    /**
     * Moves the embeddable sub-field into the scalar field and confirms
     * the scalar now holds the relocated value while the sub-field is
     * emptied.
     */
    @Test
    @DisplayName("JSON Patch moves an embeddable sub-field into a scalar")
    default void shouldMoveEmbeddableSubFieldIntoScalarUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();
        MoveCopyPatchBodies.establishValue(this, idPath, getMoveCopyEmbeddedPointer(), SEED_SUB_VALUE);

        MoveCopyPatchBodies.assertMoveRelocatesSubField(this, idPath,
            MoveCopyPatchBodies.move(getMoveCopyEmbeddedPointer(), getMoveCopyScalarPointer()),
            getMoveCopyScalarJsonPath(), getMoveCopyEmbeddedJsonPath(), SEED_SUB_VALUE);
    }
}
