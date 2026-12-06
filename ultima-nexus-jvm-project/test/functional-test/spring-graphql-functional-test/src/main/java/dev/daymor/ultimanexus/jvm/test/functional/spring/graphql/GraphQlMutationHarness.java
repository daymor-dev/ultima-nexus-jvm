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

import org.jspecify.annotations.Nullable;

/**
 * What a generated GraphQL functional suite that writes rows supplies.
 *
 * <p>
 * The suites that seed their own data do it through the entity's create
 * mutation, so they drive nothing but the GraphQL transport, and remove it
 * again through the delete mutation when the entity publishes one.
 * </p>
 *
 * {@snippet :
 *
 * String id = createRow("{ reference: \"ORD-1\" }");
 * deleteRow(id);
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @see    FTGraphQlWriteTest
 * @since  0.9.0
 */
public interface GraphQlMutationHarness extends GraphQlTestHarness {

    /**
     * Returns the name of the mutation rows are created through.
     *
     * @return the create mutation's field name.
     */
    String getCreateMutationName();

    /**
     * Returns the name of the mutation rows are removed through, or
     * {@code null} when the entity publishes none and they stay behind.
     *
     * @return the delete mutation's field name, or {@code null}.
     */
    default @Nullable String getDeleteMutationName() {

        return null;
    }

    /**
     * Creates one row through the create mutation.
     *
     * @param  input the mutation's input object literal.
     * @return       the created row's identifier.
     */
    default String createRow(final String input) {

        return getGraphQlTester().document("mutation { " + getCreateMutationName() + "(input: " + input + ") { id } }")
            .execute()
            .path(getCreateMutationName() + ".id")
            .entity(String.class)
            .get();
    }

    /**
     * Deletes one row through the delete mutation, when the entity publishes
     * one.
     *
     * @param id the row's identifier.
     */
    default void deleteRow(final String id) {

        final String deleteMutation = getDeleteMutationName();

        if (deleteMutation != null) {

            getGraphQlTester().document("mutation($id: ID!) { " + deleteMutation + "(id: $id) }")
                .variable("id", id)
                .executeAndVerify();
        }
    }
}
