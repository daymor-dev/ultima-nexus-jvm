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

package dev.daymor.ultimanexus.jvm.processor.java.jpa.schemacheck;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the tables, columns, and sequences a set of migration scripts
 * creates.
 *
 * <p>
 * The reader understands the statements a generated migration is made of —
 * {@code CREATE TABLE}, {@code ALTER TABLE … ADD COLUMN}, and
 * {@code CREATE SEQUENCE} — in a Flyway script or a Liquibase formatted-SQL
 * changelog alike; every other statement (indexes, constraints, comments)
 * changes no column and is skipped. A column's type is its declaration up to
 * the first constraint ({@code NOT NULL}, {@code DEFAULT},
 * {@code GENERATED …}). A column created {@code GENERATED … AS IDENTITY} or as
 * a serial type is one whose value the database generates, and a column
 * created {@code NOT NULL} with neither a default nor a generated value is one
 * every insert must supply. A schema-qualified name is read by its table name
 * alone, the way the mapping names it.
 * </p>
 *
 * {@snippet :
 *
 * SchemaSnapshot migrated
 *     = MigrationScriptReader.read(List.of("CREATE SEQUENCE payment_seq START WITH 1 INCREMENT BY 50;\n"
 *         + "CREATE TABLE payment (\n  id bigint not null,\n  PRIMARY KEY (id)\n);\n"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationScriptReader {

    /** The opening of a statement creating a table, up to its name. */
    private static final Pattern CREATE_TABLE
        = Pattern.compile("^create\\s+table\\s+(?:if\\s+not\\s+exists\\s+)?", Pattern.CASE_INSENSITIVE);

    /** The opening of a statement adding a column, up to the column. */
    private static final Pattern ADD_COLUMN = Pattern.compile(
        "^alter\\s+table\\s+(?:if\\s+exists\\s+)?(\\S+)\\s+add\\s+column\\s+(?:if\\s+not\\s+exists\\s+)?",
        Pattern.CASE_INSENSITIVE);

    /** A statement creating a sequence, capturing its name. */
    private static final Pattern CREATE_SEQUENCE
        = Pattern.compile("^create\\s+sequence\\s+(?:if\\s+not\\s+exists\\s+)?(\\S+)", Pattern.CASE_INSENSITIVE);

    /** The increment clause of a sequence, capturing the increment. */
    private static final Pattern INCREMENT
        = Pattern.compile("\\bincrement\\s+(?:by\\s+)?(-?\\d+)", Pattern.CASE_INSENSITIVE);

    /** The table-level clauses of a table body, which declare no column. */
    private static final Pattern TABLE_CLAUSE = Pattern
        .compile("^(primary\\s+key|unique|constraint|check|foreign\\s+key|exclude|like)\\b", Pattern.CASE_INSENSITIVE);

    /** The clause making a column an identity column. */
    private static final Pattern IDENTITY
        = Pattern.compile("\\bgenerated\\b.*\\bas\\s+identity\\b", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    /** The constraint refusing a missing value. */
    private static final Pattern NOT_NULL = Pattern.compile("\\bnot\\s+null\\b", Pattern.CASE_INSENSITIVE);

    /** The clause supplying a missing value. */
    private static final Pattern DEFAULT = Pattern.compile("\\bdefault\\b", Pattern.CASE_INSENSITIVE);

    /** The types whose column the database fills from an implicit sequence. */
    private static final List<String> SERIAL_TYPES = List.of("smallserial", "serial", "bigserial");

    /** The prefix of a comment line. */
    private static final String COMMENT = "--";

    /** The increment of a sequence that declares none. */
    private static final long DEFAULT_INCREMENT = 1L;

    private MigrationScriptReader() {

        // Not instantiable
    }

    /**
     * Returns what the scripts create, in script order.
     *
     * {@snippet :
     *
     * SchemaSnapshot migrated = MigrationScriptReader.read(environment.recorded().writtenResources().values());
     * }
     *
     * @param  scripts the scripts' contents.
     * @return         the tables, columns, and sequences they create.
     */
    public static SchemaSnapshot read(final Collection<String> scripts) {

        final SchemaSnapshot.Builder snapshot = SchemaSnapshot.builder();

        for (final String script: scripts) {

            for (final String statement: SqlText.statements(withoutComments(script))) {

                readStatement(snapshot, statement);
            }
        }
        return snapshot.build();
    }

    private static void readStatement(final SchemaSnapshot.Builder snapshot, final String statement) {

        final Matcher table = CREATE_TABLE.matcher(statement);

        if (table.find()) {

            readTable(snapshot, statement.substring(table.end()));
            return;
        }
        final Matcher column = ADD_COLUMN.matcher(statement);

        if (column.find()) {

            readColumn(snapshot, SqlText.unqualified(column.group(1)), statement.substring(column.end()));
            return;
        }
        final Matcher sequence = CREATE_SEQUENCE.matcher(statement);

        if (sequence.find()) {

            final Matcher increment = INCREMENT.matcher(statement);
            final long by;

            if (increment.find()) {

                by = Long.parseLong(increment.group(1));
            } else {

                by = DEFAULT_INCREMENT;
            }
            snapshot.sequence(SqlText.unqualified(sequence.group(1)), by);
        }
    }

    private static void readTable(final SchemaSnapshot.Builder snapshot, final String definition) {

        final int open = definition.indexOf('(');
        final int close = SqlText.closingParenthesis(definition, open);

        if (open < 0 || close < 0) {

            return;
        }
        final String table = SqlText.unqualified(definition.substring(0, open).trim());
        snapshot.table(table);

        for (final String clause: SqlText.splitTopLevel(definition.substring(open + 1, close))) {

            if (!clause.isBlank() && !TABLE_CLAUSE.matcher(clause.trim()).find()) {

                readColumn(snapshot, table, clause.trim());
            }
        }
    }

    private static void readColumn(final SchemaSnapshot.Builder snapshot, final String table, final String clause) {

        final int nameEnd = SqlText.identifierEnd(clause);
        final String name = clause.substring(0, nameEnd);
        final String rest = clause.substring(nameEnd).trim();
        final String type = rest.substring(0, SqlText.typeEnd(rest)).trim();
        final boolean generated = IDENTITY.matcher(rest).find() || SERIAL_TYPES.contains(type.toLowerCase(Locale.ROOT));
        final boolean required = !generated && NOT_NULL.matcher(rest).find() && !DEFAULT.matcher(rest).find();
        snapshot.column(table, name,
            new SchemaSnapshot.Column(type, SqlTypeFamily.ofDeclared(type), generated, required));
    }

    private static String withoutComments(final String script) {

        final StringBuilder kept = new StringBuilder(script.length());

        for (final String line: script.split("\n", -1)) {

            if (!line.trim().startsWith(COMMENT)) {

                kept.append(line).append('\n');
            }
        }
        return kept.toString();
    }
}
