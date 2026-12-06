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

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * Accumulates one {@code { ... }} block of a GraphQL schema.
 *
 * <p>
 * The schema is a small, regular language — a header, a list of indented
 * field lines, a closing brace — so building it through a block that
 * knows that shape reads far closer to the emitted text than a long run
 * of string concatenation does.
 * </p>
 *
 * {@snippet :
 *
 * String block = new GraphQlSchemaBlock("type Order").field("id", "ID!").render();
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlSchemaRenderer
 * @since  0.9.0
 */
final class GraphQlSchemaBlock {

    /** The indentation of a field line. */
    private static final String INDENT = "    ";

    /** The line separator used in the emitted schema. */
    private static final String NEWLINE = "\n";

    /** The block header, such as {@code type Order} or {@code extend type Query}. */
    private final String header;

    /** The field lines, in declaration order. */
    private final List<String> fields = new ArrayList<>();

    /**
     * Creates a block under the given header.
     *
     * @param header the text preceding the opening brace.
     */
    GraphQlSchemaBlock(final String header) {

        this.header = header;
    }

    /**
     * Adds one field line.
     *
     * @param  name the field name, including any argument list.
     * @param  type the field's GraphQL type.
     * @return      this block, for chaining.
     */
    GraphQlSchemaBlock field(final String name, final String type) {

        fields.add(name + ": " + type);
        return this;
    }

    /**
     * Returns whether the block declares no field.
     *
     * @return {@code true} when nothing was added.
     */
    boolean isEmpty() {

        return fields.isEmpty();
    }

    /**
     * Renders the block, followed by a blank line.
     *
     * @return the block text.
     */
    String render() {

        final StringJoiner joiner
            = new StringJoiner(NEWLINE, header + " {" + NEWLINE, NEWLINE + '}' + NEWLINE + NEWLINE);

        for (final String field: fields) {

            joiner.add(INDENT + field);
        }
        return joiner.toString();
    }
}
