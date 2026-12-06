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
 * Template methods shared by {@link FTPatchNestedCollectionOpsJsonPatchTest} and
 * {@link FTPatchNestedCollectionOpsMergePatchTest}, the RFC 6902 JSON Patch and RFC 7396
 * Merge Patch operation matrix on a {@code List<String>}
 * {@code @ElementCollection} nested inside an {@code @Embeddable} —
 * reached through a two-segment pointer such as
 * {@code /address/phoneNumbers}.
 *
 * <p>
 * The minimal seed leaves the nested list empty, so each test first
 * populates it wholesale, then exercises one operation and reads the
 * result back through the filtered find-all endpoint with
 * {@code ?expand=<embeddable>.<list>} — the only read path that eagerly
 * fetches the lazy nested element-collection when
 * {@code spring.jpa.open-in-view} is disabled. JSON Patch coverage:
 * append at the {@code /-} marker, insert at index {@code 0}, indexed
 * replace / remove, wholesale replace, wholesale remove, plus the two
 * RFC rejections a nested scalar list requires (a sub-path under a
 * scalar element, and a non-array value on a wholesale replace). Merge
 * Patch coverage: nested wholesale replace and explicit-{@code null}
 * clear. The generator mixes in the suite of each served strategy only when the entity
 * carries an embeddable with a nested {@code List<String>}
 * element-collection. The wire-body
 * builders live in {@link NestedCollectionPatchBodies} and the HTTP
 * drivers in {@link NestedCollectionPatchDriver}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @see    NestedCollectionPatchBodies
 * @see    NestedCollectionPatchDriver
 * @since  0.9.0
 */
public interface FTPatchNestedCollectionOpsBase extends FTTestBase {

    /** RFC 6902 JSON Patch media type. */
    String JSON_PATCH_TYPE = "application/json-patch+json";

    /** RFC 7396 JSON Merge Patch media type. */
    String MERGE_PATCH_TYPE = "application/merge-patch+json";

    /** First seeded element. */
    String ELEMENT_ALPHA = "alpha";

    /** Second seeded element. */
    String ELEMENT_BRAVO = "bravo";

    /** Replacement / appended element used by the mutation steps. */
    String ELEMENT_DELTA = "delta";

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
    String getNestedEmbeddableField();

    /**
     * Returns the nested list sub-field name (for example
     * {@code phoneNumbers}).
     *
     * @return The nested list sub-field name.
     */
    String getNestedListField();
}
