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

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Template methods shared by the whole-embeddable PATCH suites on a
 * nullable embeddable field: {@link FTPatchEmbeddableOpsJsonPatchTest}
 * (wholesale {@code replace} and sub-field {@code remove}) and
 * {@link FTPatchEmbeddableOpsMergePatchTest} (explicit-{@code null} clear).
 *
 * <p>
 * Each test seeds one entity, applies a single PATCH through
 * {@code PATCH /{id}}, then reads the entity back through
 * {@code GET /{id}} and asserts the embeddable state via a JSON path.
 * Wholesale {@code replace} of the embeddable with a one-sub-field map
 * lands that sub-field and clears the rest. Sub-field {@code remove}
 * leaves the embeddable present but empties the targeted sub-field.
 * Merge Patch {@code null} on the embeddable clears it entirely. The
 * generator mixes in the suite of each served strategy only when the entity carries an
 * embeddable with a scalar {@code String} sub-field. The wire-body builders and HTTP
 * drivers live in {@link EmbeddablePatchBodies}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchEmbeddableOpsJsonPatchTest
 * @see    FTPatchEmbeddableOpsMergePatchTest
 * @see    FTTestBase
 * @see    EmbeddablePatchBodies
 * @since  0.9.0
 */
public interface FTPatchEmbeddableOpsBase extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** Value the wholesale-replace case lands in the embeddable sub-field. */
    String REPLACED_SUB_VALUE = "Replaced sub value";

    /** Value the remove case seeds before clearing the sub-field. */
    String SEEDED_SUB_VALUE = "Sub value to remove";

    /**
     * Seeds one entity and returns its id path segment.
     *
     * @return The seeded entity's id path segment.
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * Returns the embeddable field name (for example {@code address}).
     *
     * @return The embeddable field name.
     */
    String getEmbeddableOpsField();

    /**
     * Returns the scalar sub-field name (for example {@code city}).
     *
     * @return The embeddable sub-field name.
     */
    String getEmbeddableOpsSubField();

    /**
     * Returns the JSON path reading the embeddable sub-field on the GET
     * response (for example {@code $.address.city}).
     *
     * @return The embeddable sub-field JSON path.
     */
    String getEmbeddableOpsSubJsonPath();
}
