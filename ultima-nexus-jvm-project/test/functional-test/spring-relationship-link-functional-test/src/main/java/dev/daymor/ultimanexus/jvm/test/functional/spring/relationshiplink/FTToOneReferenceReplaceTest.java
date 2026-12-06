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

/**
 * Functional test interface for replacing the to-one parent of an entity served
 * without a DTO layer by naming another parent as an id reference in a
 * {@code PUT} body.
 *
 * <p>
 * The replacement body carries the child's own identifier, as the replace
 * contract requires. The scenario reads the child back afterwards: a replacement that kept the
 * first parent would still answer {@code 200}.
 * </p>
 *
 * {@snippet :
 * class CrateFT implements FTToOneReferenceReplaceTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTToOneReferenceTest
 * @since  0.9.0
 */
public interface FTToOneReferenceReplaceTest extends FTSubResourceSupport {

    @Test
    @DisplayName("PUT naming another parent as {\"id\"} moves the child to that parent")
    default void shouldMoveTheChildToTheParentThePutNamesById() {

        final String first = subResourceParentIdPath();
        final String second = subResourceParentIdPath();
        final String child = seedChildUnder(first);

        requestClient().put()
            .uri(getBasePath() + '/' + child)
            .contentType(MediaType.APPLICATION_JSON)
            .body(replacementNamingParent(child, second))
            .exchange()
            .expectStatus()
            .isOk();

        requestClient().get()
            .uri(getBasePath() + '/' + child)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$." + subResourceParentField() + ".id")
            .isEqualTo(second);
    }

    private String replacementNamingParent(final String child, final String parentId) {

        final String named = bodyNamingParent(parentId);

        return "{\"id\":\"" + child + "\"," + named.substring(1);
    }
}
