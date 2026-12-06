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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

/**
 * The root schema fragment every generated entity fragment extends.
 *
 * <p>
 * Each entity contributes {@code extend type Query} rather than
 * {@code type Query}, so that any number of entities compose into one
 * schema. GraphQL requires the extended type to already exist, so this
 * fragment declares the three roots exactly once. Each carries a
 * throwaway field because the specification forbids an empty type; the
 * field is never resolved by anything and simply keeps the declaration
 * legal.
 * </p>
 *
 * <p>
 * The extended scalars are declared here for the same reason: GraphQL's
 * built-in set has no 64-bit integer or arbitrary-precision number, so
 * {@code Long}, {@code BigDecimal} and the date/time scalars must be
 * declared before a generated field can reference them. Spring for
 * GraphQL registers the matching coercings automatically.
 * </p>
 *
 * {@snippet :
 *
 * String roots = GraphQlRootSchema.CONTENT;
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaWriter
 * @since  0.9.0
 */
public final class GraphQlRootSchema {

    /** The file name the root fragment is written under. */
    static final String FILE_NAME = "_roots.graphqls";

    /** The root fragment's text. */
    static final String CONTENT = """
                                  scalar Long
                                  scalar BigDecimal
                                  scalar BigInteger
                                  scalar Date
                                  scalar LocalTime
                                  scalar DateTime

                                  type Query {
                                      _service: String
                                  }

                                  type Mutation {
                                      _service: String
                                  }

                                  type Subscription {
                                      _service: String
                                  }
                                  """;

    private GraphQlRootSchema() {

        // Not instantiable
    }
}
