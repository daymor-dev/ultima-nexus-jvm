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

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Functional test interface for {@code POST {parents}/{parentId}/{children}}
 * naming a parent that does not exist.
 *
 * <p>
 * The path names a resource, so a parent that is not there is a {@code 404}:
 * the store resolves the parent before it writes the child, rather than letting
 * the database refuse the dangling foreign key once the row is flushed.
 * </p>
 *
 * {@snippet :
 * class BookFT implements FTSubResourceMissingParentTest {
 *     // implement the FTSubResourceSupport hooks
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSubResourceSupport
 * @since  0.9.0
 */
public interface FTSubResourceMissingParentTest extends FTSubResourceSupport {

    @Test
    @DisplayName("POST /{parents}/{missingId}/{children} answers 404 when the parent does not exist")
    default void shouldAnswerNotFoundWhenTheParentInThePathDoesNotExist() {

        requestClient().post()
            .uri(subResourcePath(missingParentId(subResourceParentIdPath())))
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isNotFound();
    }

    /**
     * Returns an id no parent holds, shaped like the ids parents do hold.
     *
     * @param  existing an id a parent holds.
     * @return          the largest {@code long} for a numeric id, a fresh
     *                  random UUID otherwise.
     */
    private static String missingParentId(final String existing) {

        if (existing.chars().allMatch(Character::isDigit)) {

            return String.valueOf(Long.MAX_VALUE);
        }
        return UUID.randomUUID().toString();
    }
}
