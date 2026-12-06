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

package dev.daymor.ultimanexus.jvm.processor.common.codegen;

import java.util.Locale;
import java.util.Set;

/**
 * Quotes generated SQL identifiers (table and column names) that collide with
 * a SQL reserved word, so the same physical name is emitted consistently into
 * the migration DDL, the JPA mapping annotations, and the jOOQ schema.
 *
 * <p>
 * An entity named {@code Order} maps to the table name {@code order}, which is
 * a reserved word: an unquoted {@code CREATE TABLE order (...)} is a syntax
 * error, and an unquoted JPA {@code @Table(name = "order")} produces the same
 * broken DDL through Hibernate's schema export. The two SQL dialects quote
 * identifiers differently — standard SQL (and the generated migration) uses
 * double quotes, while Hibernate's annotation-level quoting uses backticks,
 * which it translates to the active dialect's quote character — so this helper
 * exposes one method per target. Both resolve to the same lower-case quoted
 * identifier on the database, keeping the migration, the entity, and jOOQ in
 * agreement.
 * </p>
 *
 * {@snippet :
 *
 * String ddl = SqlIdentifiers.quoteForDdl("order");   // "order"
 *
 * String jpa = SqlIdentifiers.quoteForJpa("order");   // `order`
 *
 * String safe = SqlIdentifiers.quoteForDdl("reference"); // reference (unchanged)
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SqlIdentifiers {

    /**
     * SQL reserved words that, used as an unquoted identifier, break either
     * the generated DDL or the Hibernate-exported schema. Kept lower-case;
     * lookups fold case. This is the practically-colliding subset of the
     * SQL:2016 and PostgreSQL reserved-word lists — the words a domain field
     * or entity is realistically named after.
     */
    private static final Set<String> RESERVED = Set.of("order", "user", "group", "table", "column", "select", "from",
        "where", "join", "value", "values", "key", "primary", "foreign", "references", "constraint", "index", "view",
        "grant", "role", "session", "default", "check", "unique", "all", "and", "or", "not", "null", "as", "by", "on",
        "in", "is", "like", "between", "case", "when", "then", "else", "end", "union", "having", "limit", "offset",
        "desc", "asc", "distinct", "into", "insert", "update", "delete", "create", "drop", "alter", "begin", "commit",
        "rollback", "transaction", "level", "current", "natural", "using", "cast", "count", "sum", "min", "max", "avg",
        "to", "set", "left", "right", "full", "outer", "inner", "cross", "type", "domain", "array", "window", "with",
        "recursive", "returning", "do", "language", "function", "procedure", "trigger", "schema", "database", "owner",
        "authorization", "collation", "comment", "concurrently", "operator", "partition", "position", "precision",
        "range", "rows", "start", "temporary", "temp", "time", "timestamp", "user_mapping");

    private SqlIdentifiers() {

        // Not instantiable
    }

    /**
     * Returns whether the given identifier collides with a SQL reserved word.
     *
     * @param  identifier the raw (unquoted) identifier.
     * @return            {@code true} when the identifier must be quoted to be
     *                    used safely as a table or column name.
     */
    public static boolean isReserved(final String identifier) {

        return RESERVED.contains(identifier.toLowerCase(Locale.ROOT));
    }

    /**
     * Returns the identifier double-quoted for raw SQL DDL when it collides
     * with a reserved word, or unchanged otherwise.
     *
     * @param  identifier the raw (unquoted) identifier.
     * @return            the DDL-safe identifier.
     */
    public static String quoteForDdl(final String identifier) {

        if (isReserved(identifier)) {

            return '"' + identifier + '"';
        }
        return identifier;
    }

    /**
     * Returns the identifier back-tick-quoted for a JPA mapping annotation
     * (Hibernate's dialect-neutral quoting convention) when it collides with a
     * reserved word, or unchanged otherwise.
     *
     * @param  identifier the raw (unquoted) identifier.
     * @return            the JPA-mapping-safe identifier.
     */
    public static String quoteForJpa(final String identifier) {

        if (isReserved(identifier)) {

            return '`' + identifier + '`';
        }
        return identifier;
    }

    /**
     * The snake-case spelling of a camel-case identifier.
     *
     * <p>
     * Lives here rather than in one renderer because every emitter that writes a
     * column or an index name needs the same answer, and two copies of a naming
     * rule are two answers waiting to disagree.
     * </p>
     *
     * {@snippet :
     *
     * String column = SqlIdentifiers.toSnakeCase("displayName"); // "display_name"
     * }
     *
     * @param  name the identifier as the model spells it.
     * @return      the snake-case spelling.
     */
    public static String toSnakeCase(final String name) {

        final StringBuilder snake = new StringBuilder(name.length() + 4);

        for (int i = 0; i < name.length(); i++) {

            final char ch = name.charAt(i);

            if (Character.isUpperCase(ch)) {

                if (i > 0) {

                    snake.append('_');
                }
                snake.append(Character.toLowerCase(ch));
            } else {

                snake.append(ch);
            }
        }
        return snake.toString();
    }
}
