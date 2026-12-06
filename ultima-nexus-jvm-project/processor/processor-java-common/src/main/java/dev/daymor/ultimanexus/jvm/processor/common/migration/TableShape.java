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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * What a table's migration creates — its sequences, columns, primary key, unique constraints, checks and
 * indexes — as the clauses the migration lock records, and the means to render any subset of them again.
 *
 * <p>
 * A table whose creation a database already applied must keep that creation byte for byte, or the migration
 * tool refuses the database. The lock therefore records each table's clauses, and a later build compares the
 * table it now derives from the entity with them: a clause it records keeps rendering in the creation, a clause
 * it does not record is added by a later script, and a recorded clause that disappeared or changed cannot be
 * expressed by adding anything.
 * </p>
 *
 * <p>
 * Each clause is the element's definition in the generated SQL — {@code title varchar not null},
 * {@code PRIMARY KEY (id)}, {@code INDEX idx_track_album_id (album_id)} — and is identified by a key: a column
 * by its name, a named constraint, index or sequence by its name, the primary key by itself, and an unnamed
 * constraint by its whole definition. Two clauses with one key and different text are the same element changed.
 * </p>
 *
 * {@snippet :
 *
 * TableShape shape = TableShape.of(model, specialColumns, sequences);
 *
 * List<String> clauses = shape.clauses();
 *
 * TableShape created = shape.restrictedTo(lock.creation("track"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TableShape {

    /** The key of the primary key, which a table has at most one of. */
    private static final String PRIMARY_KEY = "PRIMARY KEY";

    /** The prefix of a named constraint's definition. */
    private static final String CONSTRAINT = "CONSTRAINT ";

    /** The prefix of an index's definition. */
    private static final String INDEX = "INDEX ";

    /** The prefix of a unique index's definition. */
    private static final String UNIQUE_INDEX = "UNIQUE INDEX ";

    /** The prefix of a sequence's definition. */
    private static final String SEQUENCE = "SEQUENCE ";

    /** The prefix of a column's key, which no definition starts with. */
    private static final String COLUMN = "COLUMN ";

    /** The prefix of an unnamed unique constraint's definition. */
    private static final String UNIQUE = "UNIQUE (";

    /** The prefix of an unnamed check's definition. */
    private static final String CHECK = "CHECK (";

    /** Closes a column definition that refuses {@code NULL}. */
    private static final String NOT_NULL = " not null";

    /** The prefix of each named element's definition, with the prefix of its key. */
    private static final List<Map.Entry<String, String>> NAMED = List.of(Map.entry(CONSTRAINT, CONSTRAINT),
        Map.entry(UNIQUE_INDEX, INDEX), Map.entry(INDEX, INDEX), Map.entry(SEQUENCE, SEQUENCE));

    /** The prefix of each kind of key, with the word a diagnostic names the kind by. */
    private static final List<Map.Entry<String, String>> KINDS = List.of(Map.entry(COLUMN, "column"),
        Map.entry(INDEX, "index"), Map.entry(SEQUENCE, "sequence"), Map.entry(PRIMARY_KEY, "primary key"));

    /** The table the shape belongs to, carrying what the shape leaves aside: its references. */
    private final SchemaModel shaped;

    /** The columns, declared ones first and the framework-injected ones after them. */
    private final List<SchemaModel.Column> columns;

    /** The sequences created before the table. */
    private final List<RelationalMapping.Sequence> idSequences;

    private TableShape(
        final SchemaModel model, final List<SchemaModel.Column> allColumns,
        final List<RelationalMapping.Sequence> tableSequences) {

        this.shaped = model;
        this.columns = Collections.unmodifiableList(new ArrayList<>(allColumns));
        this.idSequences = Collections.unmodifiableList(new ArrayList<>(tableSequences));
    }

    /**
     * The shape a table's migration creates.
     *
     * @param  model          the table.
     * @param  specialColumns the framework-injected columns rendered after the declared ones.
     * @param  sequences      the sequences created before the table.
     * @return                the shape.
     */
    static TableShape of(
        final SchemaModel model, final List<SpecialColumn> specialColumns,
        final List<RelationalMapping.Sequence> sequences) {

        final List<SchemaModel.Column> all = new ArrayList<>(model.columns());

        for (final SpecialColumn special: specialColumns) {

            all.add(new SchemaModel.Column(special.name(), special.sqlType(), special.nullable(), false, false,
                special.addDefault()));
        }
        final List<SchemaModel.UniqueConstraint> uniques
            = model.uniqueConstraints().stream().filter(unique -> !unique.columns().isEmpty()).toList();
        return new TableShape(model.withColumns(all).withShape(uniques, model.indexes(), model.checks()), all,
            sequences);
    }

    /**
     * The key identifying the element a clause defines, so that the same element with another definition is
     * recognised as changed rather than as one removed and one added.
     *
     * @param  clause the clause.
     * @return        its key.
     */
    static String keyOf(final String clause) {

        if (clause.startsWith(PRIMARY_KEY)) {

            return PRIMARY_KEY;
        }

        if (clause.startsWith(UNIQUE) || clause.startsWith(CHECK)) {

            return clause;
        }

        return NAMED.stream()
            .filter(named -> clause.startsWith(named.getKey()))
            .findFirst()
            .map(named -> named.getValue() + LockClauses.firstWord(clause.substring(named.getKey().length())))
            .orElseGet(() -> COLUMN + LockClauses.firstWord(clause));
    }

    /**
     * Describes the element a clause defines, for a diagnostic.
     *
     * @param  clause the clause.
     * @return        a phrase such as {@code column 'title varchar not null'}.
     */
    static String describe(final String clause) {

        final String key = keyOf(clause);
        final String kind = KINDS.stream()
            .filter(prefix -> key.startsWith(prefix.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse("constraint");
        return kind + " '" + clause + "'";
    }

    /**
     * The name of the column a clause defines, as written in the clause.
     *
     * @param  clause the clause.
     * @return        the column's name, or {@code null} when the clause defines no column.
     */
    static @Nullable String columnNameOf(final String clause) {

        final String key = keyOf(clause);

        if (key.startsWith(COLUMN)) {

            return key.substring(COLUMN.length());
        }
        return null;
    }

    /**
     * The shape with the columns the table has dropped added back, as the lock recorded their definitions: the
     * creation and additions that created them keep rendering them, byte for byte.
     *
     * @param  definitions the dropped columns' definitions, such as {@code shared boolean not null}.
     * @return             the shape, or this one when nothing was dropped.
     */
    TableShape withDropped(final List<String> definitions) {

        if (definitions.isEmpty()) {

            return this;
        }
        final List<SchemaModel.Column> all = new ArrayList<>(columns);

        for (final String definition: definitions) {

            final String name = LockClauses.firstWord(definition);
            final String type = definition.substring(name.length()).strip();
            final boolean required = type.endsWith(NOT_NULL);
            String sqlType = type;

            if (required) {

                sqlType = type.substring(0, type.length() - NOT_NULL.length());
            }
            all.add(new SchemaModel.Column(name.replaceAll("^[\"`]|[\"`]$", ""), sqlType, !required, false, false));
        }
        return new TableShape(shaped.withColumns(all), all, idSequences);
    }

    /**
     * Whether a clause defines the primary key.
     *
     * @param  clause the clause.
     * @return        whether it is the primary key.
     */
    static boolean isPrimaryKey(final String clause) {

        return PRIMARY_KEY.equals(keyOf(clause));
    }

    /**
     * Whether a clause defines a unique constraint, a unique index or a check: an element that existing rows can
     * violate.
     *
     * @param  clause the clause.
     * @return        whether adding it to a table holding rows can fail.
     */
    static boolean isRowConstraint(final String clause) {

        String body = clause;

        if (clause.startsWith(CONSTRAINT)) {

            final String rest = clause.substring(CONSTRAINT.length());
            body = rest.substring(LockClauses.firstWord(rest).length()).stripLeading();
        }
        return body.startsWith(UNIQUE) || body.startsWith(CHECK) || clause.startsWith(UNIQUE_INDEX);
    }

    /**
     * The clauses of the shape, in the order its creation renders them: sequences, columns, primary key, unique
     * constraints, checks, indexes.
     *
     * @return the clauses.
     */
    List<String> clauses() {

        final List<String> clauses = new ArrayList<>();
        idSequences.forEach(sequence -> clauses.add(normalized(DdlDefinitions.sequenceDefinition(sequence))));
        columns.forEach(column -> clauses.add(normalized(DdlDefinitions.columnDefinition(column))));
        final String primaryKey = DdlDefinitions.primaryKeyDefinition(columns);

        if (!primaryKey.isEmpty()) {

            clauses.add(primaryKey);
        }
        shaped.uniqueConstraints().forEach(unique -> clauses.add(normalized(DdlDefinitions.uniqueDefinition(unique))));
        shaped.checks().forEach(check -> clauses.add(normalized(DdlDefinitions.checkDefinition(check))));
        shaped.indexes().forEach(index -> clauses.add(normalized(DdlConstraints.indexDefinition(index))));
        return Collections.unmodifiableList(clauses);
    }

    /**
     * The part of the shape the given clauses name, each element in the order the clauses list it.
     *
     * @param  recorded the clauses to keep, as the lock records them.
     * @return          the elements of this shape whose key a recorded clause names.
     */
    TableShape restrictedTo(final List<String> recorded) {

        final Map<String, Integer> positions = new LinkedHashMap<>();

        for (final String clause: recorded) {

            positions.putIfAbsent(keyOf(clause), positions.size());
        }
        final List<SchemaModel.Column> keptColumns = kept(columns, DdlDefinitions::columnDefinition, positions);
        final SchemaModel model = shaped.withColumns(keptColumns)
            .withShape(kept(shaped.uniqueConstraints(), DdlDefinitions::uniqueDefinition, positions),
                kept(shaped.indexes(), DdlConstraints::indexDefinition, positions),
                kept(shaped.checks(), DdlDefinitions::checkDefinition, positions));
        return new TableShape(model, keptColumns, kept(idSequences, DdlDefinitions::sequenceDefinition, positions));
    }

    /**
     * Compares the shape with the clauses a lock records for the table.
     *
     * @param  recorded every clause the lock records for the table, its creation's and its alterations'.
     * @return          what was removed, changed and added since.
     */
    Difference differenceFrom(final List<String> recorded) {

        final Map<String, String> current = new LinkedHashMap<>();
        clauses().forEach(clause -> current.put(keyOf(clause), clause));
        final Map<String, String> before = new LinkedHashMap<>();
        recorded.forEach(clause -> before.put(keyOf(clause), normalized(clause)));
        final List<String> removed = new ArrayList<>();
        final List<Map.Entry<String, String>> changed = new ArrayList<>();

        for (final Map.Entry<String, String> element: before.entrySet()) {

            final String now = current.get(element.getKey());

            if (now == null) {

                removed.add(element.getValue());
            } else if (!now.equals(element.getValue())) {

                changed.add(Map.entry(element.getValue(), now));
            }
        }
        final List<String> added = new ArrayList<>();

        for (final Map.Entry<String, String> element: current.entrySet()) {

            if (!before.containsKey(element.getKey())) {

                added.add(element.getValue());
            }
        }
        return new Difference(removed, changed, added);
    }

    /**
     * The column a clause defines.
     *
     * @param  clause the clause.
     * @return        the column whose key the clause carries, or {@code null} when it defines no column of the
     *                shape.
     */
    SchemaModel.@Nullable Column columnDefinedBy(final String clause) {

        final String key = keyOf(clause);

        for (final SchemaModel.Column column: columns) {

            if (keyOf(normalized(DdlDefinitions.columnDefinition(column))).equals(key)) {

                return column;
            }
        }
        return null;
    }

    /**
     * The table the shape renders, its columns including the framework-injected ones.
     *
     * @return the table.
     */
    SchemaModel table() {

        return shaped;
    }

    /**
     * The sequences created before the table.
     *
     * @return the sequences.
     */
    List<RelationalMapping.Sequence> sequences() {

        return idSequences;
    }

    private static <T> List<T> kept(
        final List<T> elements, final Function<T, String> definition, final Map<String, Integer> positions) {

        return elements.stream()
            .filter(element -> positions.containsKey(keyOf(normalized(definition.apply(element)))))
            .sorted(Comparator.comparingInt(element -> positions.get(keyOf(normalized(definition.apply(element))))))
            .toList();
    }

    // A lock line holds one clause per element on one line, so a definition spanning lines is folded onto one.
    static String normalized(final String definition) {

        return definition.strip().replaceAll("\\s+", " ");
    }

    /**
     * What changed in a table since the lock recorded it.
     *
     * @param  removed the recorded clauses whose element the table no longer has.
     * @param  changed each recorded clause whose element the table now defines otherwise, with that definition.
     * @param  added   the clauses of the elements the lock does not record yet, in creation order.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    record Difference(List<String> removed, List<Map.Entry<String, String>> changed, List<String> added) {

        /**
         * Creates the difference with order-preserving copies of its lists.
         *
         * @param removed the removed clauses.
         * @param changed the changed clauses.
         * @param added   the added clauses.
         */
        Difference {

            removed = Collections.unmodifiableList(new ArrayList<>(removed));
            changed = Collections.unmodifiableList(new ArrayList<>(changed));
            added = Collections.unmodifiableList(new ArrayList<>(added));
        }
    }
}
