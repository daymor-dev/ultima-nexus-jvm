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

package dev.daymor.ultimanexus.jvm.test.functional.spring.graphql;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The assertions a generated GraphQL update mutation must satisfy.
 *
 * <p>
 * The generator mixes this suite in only for an entity that publishes the update mutation. It writes a row,
 * updates it with a value in every field the input publishes and reads it back by id, like
 * {@link FTGraphQlWriteTest} does for create.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlReadTest, FTGraphQlUpdateTest {
 *     // accessors only
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlWriteTest
 * @since  0.9.0
 */
public interface FTGraphQlUpdateTest extends FTGraphQlWriteTest {

    /**
     * Returns the name of the update mutation.
     *
     * @return the update mutation's field name.
     */
    String getUpdateMutationName();

    /**
     * Asserts every field written through the update mutation reads back.
     */
    @Test
    @DisplayName("update<Type> converts and stores every input field")
    default void shouldReadBackEveryWrittenFieldWhenUpdated() {

        final String id = createRow(graphQlWriteInput());
        getGraphQlTester().document("mutation($id: ID!) { "
            + getUpdateMutationName()
            + "(id: $id, input: "
            + graphQlWriteInput()
            + ") { id } }").variable("id", id).executeAndVerify();
        final List<String> mismatches = mismatchesOf(id);
        deleteRow(id);

        Assertions.assertTrue(mismatches.isEmpty(), () -> NOT_STORED_AS_WRITTEN + mismatches);
    }
}
