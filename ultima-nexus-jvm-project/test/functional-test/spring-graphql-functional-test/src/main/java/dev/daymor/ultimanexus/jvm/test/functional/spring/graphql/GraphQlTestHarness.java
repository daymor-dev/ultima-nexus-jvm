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

import org.springframework.graphql.test.tester.GraphQlTester;

/**
 * What a generated GraphQL functional suite supplies.
 *
 * <p>
 * A generated suite implements only these accessors; the assertions come
 * from the suites that extend this harness. That split is what keeps the
 * generator emitting data rather than logic.
 * </p>
 *
 * {@snippet :
 *
 * class OrderGraphQlFT implements FTGraphQlReadTest {
 *
 *     @Override
 *     public GraphQlTester getGraphQlTester() {
 *
 *         return tester;
 *     }
 *
 *     @Override
 *     public String getQueryFieldName() {
 *
 *         return "orders";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTGraphQlReadTest
 * @since  0.9.0
 */
public interface GraphQlTestHarness {

    /**
     * Returns the tester the suite drives the GraphQL endpoint through.
     *
     * @return the GraphQL tester.
     */
    GraphQlTester getGraphQlTester();

    /**
     * Returns the {@code Query} field name of the entity's collection
     * read.
     *
     * @return the list-query field name.
     */
    String getListFieldName();

    /**
     * Returns the GraphQL type name the entity is published under.
     *
     * @return the GraphQL type name.
     */
    String getGraphQlTypeName();
}
