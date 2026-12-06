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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functional test interface for {@code POST {parents}/with-{children}} when one
 * child is invalid: the whole request is refused and nothing is stored.
 *
 * <p>
 * The invalid child is the third of three, so the refusal names it by its place
 * in the list ({@code books[2].title}), and the two valid children before it must
 * not be left behind, nor the parent.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTCreateWithChildrenRefusedTest {
 *     // implement the FTCreateWithChildrenSupport hooks and the invalid child
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTCreateWithChildrenSupport
 * @since  0.9.0
 */
public interface FTCreateWithChildrenRefusedTest extends FTCreateWithChildrenSupport {

    /**
     * Returns a child create body that breaks a constraint, naming the field
     * the refusal names.
     *
     * @return the JSON body.
     */
    String createWithChildrenInvalidChildJson();

    /**
     * Returns the field of a child the invalid body breaks.
     *
     * @return the field name, for example {@code title}.
     */
    String createWithChildrenInvalidChildField();

    @Test
    @DisplayName("POST /{parents}/with-{children} refuses the whole request and stores nothing when a child is invalid")
    default void shouldStoreNothingWhenOneChildIsInvalid() {

        final long parentsBefore = createWithChildrenParentRows();
        final long childrenBefore = createWithChildrenChildRows();
        final String refused = createWithChildrenCollection() + "[2]." + createWithChildrenInvalidChildField();

        requestClient().post()
            .uri(createWithChildrenPath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(createWithChildrenBody(createWithChildrenChildJson(), createWithChildrenChildJson(),
                createWithChildrenInvalidChildJson()))
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[*].field")
            .<List<String>>value(fields -> assertTrue(fields.contains(refused),
                () -> "the 400 must name " + refused + ", but named " + fields));

        assertEquals(parentsBefore, createWithChildrenParentRows(), "no parent is stored");
        assertEquals(childrenBefore, createWithChildrenChildRows(), "no child is stored");
    }
}
