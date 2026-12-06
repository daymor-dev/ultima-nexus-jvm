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

/**
 * What a generated GraphQL suite that filters its own rows supplies.
 *
 * <p>
 * The filter and count suites both seed rows whose anchor field carries a
 * value unique to the test, then narrow on that field, so they share how
 * the field is named and how a row carrying a given value is written.
 * </p>
 *
 * {@snippet :
 *
 * String input = graphQlSeedInput("ORD-1"); // { reference: "ORD-1" }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlFilterTest
 * @see    FTGraphQlCountTest
 * @since  0.9.0
 */
public interface GraphQlFilterHarness extends GraphQlMutationHarness {

    /**
     * Returns the plain {@code String} field the filter assertions narrow on.
     *
     * @return the field name, the prefix of every filter component.
     */
    String getFilterField();

    /**
     * Returns the create mutation's input literal with the filter field set
     * to the given value and every other required field set to a valid
     * sample.
     *
     * @param  value the filter field's value.
     * @return       the GraphQL input object literal.
     */
    String graphQlSeedInput(String value);
}
