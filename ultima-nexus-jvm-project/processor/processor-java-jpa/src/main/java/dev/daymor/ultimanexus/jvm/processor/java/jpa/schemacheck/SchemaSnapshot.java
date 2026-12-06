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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The tables, columns, and sequences one side of a schema declares — either
 * what a generated mapping expects to find, or what a generated migration
 * creates.
 *
 * <p>
 * Identifiers are kept the way the database folds them: unquoted and in
 * lower case, so {@code "order"}, {@code `order`} and {@code ORDER} name one
 * table. Tables, columns, and sequences keep the order they were declared
 * in, so a report lists them the way the source does.
 * </p>
 *
 * {@snippet :
 *
 * SchemaSnapshot snapshot = SchemaSnapshot.builder()
 *     .column("company", "id", new SchemaSnapshot.Column("uuid", SqlTypeFamily.UUID, false, false))
 *     .sequence("company_seq", 50)
 *     .build();
 * }
 *
 * @param  tables     the columns of each table, both in declaration order.
 * @param  sequences  the increment of each sequence, in declaration order.
 * @param  unresolved what the side declares but the reader could not
 *                    resolve into a table.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record SchemaSnapshot(
    Map<String, Map<String, Column>> tables, Map<String, Long> sequences, List<String> unresolved) {

    /**
     * Defensively copies every component, keeping the declaration order of
     * tables, columns, and sequences.
     */
    public SchemaSnapshot {

        final Map<String, Map<String, Column>> copy = new LinkedHashMap<>(tables.size());
        tables.forEach((table, columns) -> copy.put(table, Collections.unmodifiableMap(new LinkedHashMap<>(columns))));
        tables = Collections.unmodifiableMap(copy);
        sequences = Collections.unmodifiableMap(new LinkedHashMap<>(sequences));
        unresolved = List.copyOf(unresolved);
    }

    /**
     * Starts an empty snapshot.
     *
     * {@snippet :
     *
     * SchemaSnapshot.Builder builder = SchemaSnapshot.builder();
     * }
     *
     * @return a builder with no table.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Folds an identifier the way the database does: without its quotes and in
     * lower case.
     *
     * {@snippet :
     *
     * String name = SchemaSnapshot.identifier("\"order\"");
     * }
     *
     * @param  identifier the identifier as declared.
     * @return            the folded identifier.
     */
    public static String identifier(final String identifier) {

        final String trimmed = identifier.trim();
        final int length = trimmed.length();

        if (length >= 2 && isQuote(trimmed.charAt(0)) && trimmed.charAt(length - 1) == trimmed.charAt(0)) {

            return trimmed.substring(1, length - 1).toLowerCase(Locale.ROOT);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Returns the columns of a table.
     *
     * {@snippet :
     *
     * Map<String, SchemaSnapshot.Column> columns = snapshot.columnsOf("payment");
     * }
     *
     * @param  table the folded table name.
     * @return       its columns, or {@code null} when the table is not
     *               declared.
     */
    public @Nullable Map<String, Column> columnsOf(final String table) {

        return tables.get(table);
    }

    private static boolean isQuote(final char ch) {

        return ch == '"' || ch == '`';
    }

    /**
     * One column: the type it is declared with, the family that type
     * belongs to, whether the database generates its values, and whether an
     * insert must supply one.
     *
     * <p>
     * The family is not always the declared type's own: a mapped column whose
     * definition names a database type keeps the family of its Java type,
     * because the provider resolves the column from both.
     * </p>
     *
     * {@snippet :
     *
     * SchemaSnapshot.Column id = new SchemaSnapshot.Column("bigint", SqlTypeFamily.BIGINT, true, false);
     * }
     *
     * @param  declaredType the declared type, arguments included.
     * @param  family       the family the column is compared by.
     * @param  generatedKey whether the database generates the column's
     *                      value on insert.
     * @param  required     whether an insert must supply a value: the
     *                      column is {@code NOT NULL}, has no default, and
     *                      is not generated. Always {@code false} on the
     *                      mapped side, which writes every column it maps.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Column(String declaredType, SqlTypeFamily family, boolean generatedKey, boolean required) {}

    /**
     * Accumulates a snapshot; the first declaration of a table column or a
     * sequence wins, so a column several subtypes share is kept once.
     *
     * {@snippet :
     *
     * SchemaSnapshot snapshot = SchemaSnapshot.builder().table("company").build();
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Builder {

        /** The accumulated tables. */
        private final Map<String, Map<String, Column>> tableColumns = new LinkedHashMap<>();

        /** The accumulated sequences. */
        private final Map<String, Long> sequenceIncrements = new LinkedHashMap<>();

        /** The accumulated unresolved declarations. */
        private final List<String> unresolvedDeclarations = new ArrayList<>();

        /**
         * Declares a table, with no column yet.
         *
         * {@snippet :
         *
         * builder.table("payment");
         * }
         *
         * @param  table the table name, folded here.
         * @return       this builder.
         */
        public Builder table(final String table) {

            tableColumns.computeIfAbsent(identifier(table), key -> new LinkedHashMap<>());
            return this;
        }

        /**
         * Declares a column of a table, declaring the table when needed.
         *
         * {@snippet :
         *
         * builder.column("payment", "id", new SchemaSnapshot.Column("bigint", SqlTypeFamily.BIGINT, true, false));
         * }
         *
         * @param  table  the table name, folded here.
         * @param  name   the column name, folded here.
         * @param  column the column's type.
         * @return        this builder.
         */
        public Builder column(final String table, final String name, final Column column) {

            tableColumns.computeIfAbsent(identifier(table), key -> new LinkedHashMap<>())
                .putIfAbsent(identifier(name), column);
            return this;
        }

        /**
         * Declares a sequence.
         *
         * {@snippet :
         *
         * builder.sequence("payment_seq", 50);
         * }
         *
         * @param  name      the sequence name, folded here.
         * @param  increment how far each call advances it.
         * @return           this builder.
         */
        public Builder sequence(final String name, final long increment) {

            sequenceIncrements.putIfAbsent(identifier(name), increment);
            return this;
        }

        /**
         * Records a declaration the reader could not resolve, so the comparison
         * reports it rather than passing over it.
         *
         * {@snippet :
         *
         * builder.unresolved("field Payment.meta has a type no column can hold");
         * }
         *
         * @param  description what could not be resolved, and where.
         * @return             this builder.
         */
        public Builder unresolved(final String description) {

            unresolvedDeclarations.add(description);
            return this;
        }

        /**
         * Builds the snapshot.
         *
         * {@snippet :
         *
         * SchemaSnapshot snapshot = builder.build();
         * }
         *
         * @return the immutable snapshot.
         */
        public SchemaSnapshot build() {

            return new SchemaSnapshot(tableColumns, sequenceIncrements, unresolvedDeclarations);
        }
    }
}
