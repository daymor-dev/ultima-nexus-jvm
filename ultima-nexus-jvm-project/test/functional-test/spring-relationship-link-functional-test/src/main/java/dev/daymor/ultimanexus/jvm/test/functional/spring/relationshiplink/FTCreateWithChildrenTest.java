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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpSeededIds;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Functional test interface for {@code POST {parents}/with-{children}}: a parent
 * stored together with its children in one request.
 *
 * <p>
 * The scenario sends a parent with three children, expects the parent and the
 * children back with their ids, in the order they were sent, and reads every
 * stored row back through its own endpoint, because a response built from the
 * request would still show a row the store dropped.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTCreateWithChildrenTest {
 *     // implement the FTCreateWithChildrenSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCreateWithChildrenSupport
 * @since  0.9.0
 */
public interface FTCreateWithChildrenTest extends FTCreateWithChildrenSupport {

    /** How many children the scenario sends. */
    int CHILDREN = 3;

    @Test
    @DisplayName("POST /{parents}/with-{children} stores the parent and every child in one request")
    default void shouldStoreTheParentAndEveryChildWhenCreatedTogether() {

        final long parentsBefore = createWithChildrenParentRows();
        final long childrenBefore = createWithChildrenChildRows();
        final String collection = createWithChildrenCollection();

        final byte[] created = requestClient().post()
            .uri(createWithChildrenPath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(createWithChildrenBody(createWithChildrenValidChildren(CHILDREN)))
            .exchange()
            .expectStatus()
            .isCreated()
            .expectHeader()
            .exists(HttpHeaders.LOCATION)
            .expectBody()
            .jsonPath("$." + collection + ".length()")
            .isEqualTo(CHILDREN)
            .returnResult()
            .getResponseBodyContent();

        assertEquals(parentsBefore + 1, createWithChildrenParentRows(), "the parent is stored once");
        assertEquals(childrenBefore + CHILDREN, createWithChildrenChildRows(), "every child is stored");
        requestClient().get()
            .uri(createWithChildrenParentBasePath()
                + '/'
                + HttpSeededIds.readIdPath(created, "$." + createWithChildrenParentField() + ".id"))
            .exchange()
            .expectStatus()
            .isOk();

        for (int position = 0; position < CHILDREN; position++) {

            requestClient().get()
                .uri(getBasePath()
                    + '/'
                    + HttpSeededIds.readIdPath(created, "$." + collection + '[' + position + "].id"))
                .exchange()
                .expectStatus()
                .isOk();
        }
    }
}
