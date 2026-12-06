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
 * Functional test interface for a to-one relationship of an entity served
 * without a DTO layer: the create names the parent as an id reference and the
 * read renders it the same way.
 *
 * <p>
 * A lazily loaded parent is never read or written as the related row over REST
 * JSON. It travels as {@code {"id": "..."}}: the response carries the
 * reference, and the body of a create names the parent by it. The scenario
 * reads the child back through its own endpoint rather than trusting the
 * create's response, because a reference the store silently dropped would still
 * be echoed by a response built from the request.
 * </p>
 *
 * {@snippet :
 * class CrateFT implements FTToOneReferenceTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceSupport
 * @see    FTToOneReferenceReplaceTest
 * @see    FTToOneReferencePatchTest
 * @since  0.9.0
 */
public interface FTToOneReferenceTest extends FTSubResourceSupport {

    @Test
    @DisplayName("POST naming the parent as {\"id\"} stores it and GET renders it as the same id reference")
    default void shouldStoreAndRenderTheParentAsAnIdReference() {

        final String parent = subResourceParentIdPath();

        final byte[] created = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(bodyNamingParent(parent))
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
