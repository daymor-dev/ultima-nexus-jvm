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
 * An RFC 6902 JSON Patch op targeting a relationship collection is rejected with HTTP 400.
 *
 * <p>
 * The generator mixes this suite in only when the entity serves the strategy and carries a relationship
 * collection.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FTPatchRelationshipRejectionBase
 * @since  0.9.0
 */
public interface FTPatchRelationshipRejectionJsonPatchTest extends FTPatchRelationshipRejectionBase {

    /**
     * Rejects a JSON Patch {@code add} that appends to the relationship
     * collection through the entity body.
     */
    @Test
    @DisplayName("JSON Patch rejects a relationship-collection append through the body")
    default void shouldRejectRelationshipCollectionPatchUnderJsonPatch() {

        final String idPath = createAndPersistEntityReturningIdPath();

        assertPatchRejected(idPath, JSON_PATCH_TYPE,
            "[{\"op\":\"add\",\"path\":\"/" + getRelationshipRejectionField() + "/-\",\"value\":{}}]");
    }
}
