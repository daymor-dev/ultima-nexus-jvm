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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.graphql.test.tester.GraphQlTester;

/**
 * The assertions a generated GraphQL create and update mutation must
 * satisfy.
 *
 * <p>
 * A GraphQL input carries identifiers, enum constants and timestamps as
 * strings, and small integers as {@code Int}; the mutation has to turn each
 * back into the entity's own field type. These assertions write a row with
 * a value in every field the input publishes and read it back by id, so a
 * field the resolver cannot convert fails here rather than in production.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlReadTest, FTGraphQlWriteTest {
 *     // accessors only
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlMutationHarness
 * @since  0.9.0
 */
public interface FTGraphQlWriteTest extends GraphQlMutationHarness {

    /** Opens the failure message listing the fields that did not read back as written. */
    String NOT_STORED_AS_WRITTEN = "fields not stored as written: ";

    /**
     * Returns the {@code Query} field name of the by-id read the written row
     * is read back through.
     *
     * @return the by-id query's field name.
     */
    String getByIdFieldName();

    /**
     * Returns the input literal setting every field the input publishes to a
     * valid sample.
     *
     * @return the GraphQL input object literal.
     */
    String graphQlWriteInput();

    /**
     * Returns the fields the input literal sets.
     *
     * @return the written field names.
     */
    List<String> writtenFields();

    /**
     * Returns the fields whose value reads back exactly as written, with that
     * value — the text-like fields, whose rendering does not vary.
     *
     * @return the expected value of each exactly comparable field.
     */
    Map<String, String> exactlyWrittenValues();

    /**
     * Asserts every field written through the create mutation reads back.
     */
    @Test
    @DisplayName("create<Type> converts and stores every input field")
    default void shouldReadBackEveryWrittenFieldWhenCreated() {

        final String id = createRow(graphQlWriteInput());
        final List<String> mismatches = mismatchesOf(id);
        deleteRow(id);

        Assertions.assertTrue(mismatches.isEmpty(), () -> NOT_STORED_AS_WRITTEN + mismatches);
    }

    /**
     * Reads the row back by id and lists the written fields that did not read back as written.
     *
     * @param  id the row's identifier.
     * @return    one {@code field=value} entry per mismatching field; empty when every field was stored as written.
     */
    default List<String> mismatchesOf(final String id) {

        final GraphQlTester.Response response = getGraphQlTester()
            .document(
                "query($id: ID!) { " + getByIdFieldName() + "(id: $id) { " + String.join(" ", writtenFields()) + " } }")
            .variable("id", id)
            .execute();
        final Map<String, String> exact = exactlyWrittenValues();
        final List<String> mismatches = new ArrayList<>();

        for (final String field: writtenFields()) {

            final String read = response.path(getByIdFieldName() + '.' + field).entity(String.class).get();

            if (read == null || !read.equals(exact.getOrDefault(field, read))) {

                mismatches.add(field + '=' + read);
            }
        }
        return mismatches;
    }
}
