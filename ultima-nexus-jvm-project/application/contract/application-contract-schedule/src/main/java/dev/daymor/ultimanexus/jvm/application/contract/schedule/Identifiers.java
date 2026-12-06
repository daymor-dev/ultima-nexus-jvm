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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.util.regex.Pattern;

/**
 * The identifier grammar every purge statement is built from.
 *
 * <p>
 * Table and column names come from the entity mapping at build time and are spliced into the purge statements,
 * which a bind parameter cannot carry. They are therefore checked against a strict grammar, so a name that is not a
 * plain, optionally quoted and schema-qualified identifier is refused before it can reach a statement.
 * </p>
 *
 * {@snippet :
 *
 * Identifiers.requireTable("table", "app.login_attempt");
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryTarget
 * @since  0.9.0
 */
final class Identifiers {

    /** A plain or double-quoted identifier. */
    private static final String IDENTIFIER = "(?:[A-Za-z_][A-Za-z0-9_]*|\"[A-Za-z_][A-Za-z0-9_]*\")";

    /** An identifier, optionally qualified by a schema. */
    private static final Pattern QUALIFIED = Pattern.compile(IDENTIFIER + "(?:\\." + IDENTIFIER + ")?");

    /** A single identifier. */
    private static final Pattern SIMPLE = Pattern.compile(IDENTIFIER);

    private Identifiers() {

        // Not instantiable
    }

    /**
     * Refuses a table name that is not a plain, optionally schema-qualified identifier.
     *
     * @param  role                     the role of the name, for the diagnostic
     * @param  table                    the table name
     * @throws IllegalArgumentException when the name is malformed
     */
    static void requireTable(final String role, final String table) {

        require(QUALIFIED, role, table);
    }

    /**
     * Refuses a column name that is not a single plain identifier.
     *
     * @param  role                     the role of the name, for the diagnostic
     * @param  column                   the column name
     * @throws IllegalArgumentException when the name is malformed
     */
    static void requireColumn(final String role, final String column) {

        require(SIMPLE, role, column);
    }

    private static void require(final Pattern grammar, final String role, final String identifier) {

        if (!grammar.matcher(identifier).matches()) {

            throw new IllegalArgumentException("The " + role + " of an expiry target must be a plain identifier.");
        }
    }
}
