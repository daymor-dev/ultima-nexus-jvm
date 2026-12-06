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

package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiplink;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpSeededIds;

/**
 * Functional test interface for {@code POST {parents}/{parentId}/{children}} on
 * an entity whose own representation does not carry its parent.
 *
 * <p>
 * An entity served as-is renders a lazily loaded parent as nothing, so reading
 * the child back cannot show which parent it was filed under. The listing
 * under the parent can: it is filtered on the stored reference, so a child the
 * store filed under no parent, or under another one, is missing from it. The
 * scenario creates the child under one parent and finds it listed there, and
 * only there.
 * </p>
 *
 * {@snippet :
 * class CrateFT implements FTSubResourceCreateListedTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceCreateTest
 * @since  0.9.0
 */
public interface FTSubResourceCreateListedTest extends FTSubResourceSupport {

    @Test
    @DisplayName("POST /{parents}/{parentId}/{children} lists the child under the parent the path names")
    default void shouldListTheCreatedChildUnderTheParentInThePath() {

        final String parent = subResourceParentIdPath();
        final String other = subResourceParentIdPath();

        final byte[] created = requestClient().post()
            .uri(subResourcePath(parent))
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBodyContent();
        final String listing = "$.content[?(@.id == '" + HttpSeededIds.readIdPath(created) + "')]";

        requestClient().get()
            .uri(subResourcePath(parent))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(listing)
            .exists();
        requestClient().get()
            .uri(subResourcePath(other))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(listing)
            .doesNotExist();
    }
}
