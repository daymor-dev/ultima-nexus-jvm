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
 * Functional test interface for {@code POST {parents}/{parentId}/{children}} —
 * a child created under the parent the path names.
 *
 * <p>
 * The body names no parent: the path is the source of truth. The scenario reads
 * the child back through its own endpoint rather than trusting the create's
 * response, because a reference the store silently dropped would still be
 * echoed by a response built from the request.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTSubResourceCreateTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceSupport
 * @since  0.9.0
 */
public interface FTSubResourceCreateTest extends FTSubResourceSupport {

    @Test
    @DisplayName("POST /{parents}/{parentId}/{children} files the child under the parent the path names")
    default void shouldFileTheCreatedChildUnderTheParentInThePath() {

        final String parent = subResourceParentIdPath();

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

        requestClient().get()
            .uri(getBasePath() + '/' + HttpSeededIds.readIdPath(created))
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + subResourceParentField() + ".id")
            .isEqualTo(parent);
    }
}
