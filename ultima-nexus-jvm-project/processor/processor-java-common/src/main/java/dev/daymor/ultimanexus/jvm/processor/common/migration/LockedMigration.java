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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.schemadoc.SchemaModel;

/**
 * Resolves, against the migration lock, what each table's migration holds: its creation exactly as the lock
 * records it, every later addition the lock records, and — for what the table gained since — one new addition at
 * the next free version.
 *
 * <p>
 * Only additions are expressible on a table a database may already hold: a new column, a new plain index, a new
 * foreign key. A recorded element the table no longer has, or now defines otherwise, a new column that is
 * required, a new unique constraint, unique index or check, a changed foreign key, and a table the lock records
 * that no entity maps any more are refused, each as a {@link MigrationRefusal} naming the element and the fix; a
 * refused table gains no addition, so the lock keeps describing what the database holds.
 * </p>
 *
 * {@snippet :
 *
 * LockedMigration locked = new LockedMigration(schema, MigrationLock.from(options));
 *
 * LockedMigration.LockedTable track = locked.resolve(trackModel);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LockedMigration {

    /** Opens a diagnostic naming the entity. */
    private static final String ENTITY = "Entity ";

    /** Follows the entity in a diagnostic about an element it adds. */
    private static final String ADDS_THE = " adds the ";

    /** Introduces the table an element belongs to. */
    private static final String OF_TABLE = " of table ";

    /** Introduces the table an element is added to. */
    private static final String TO_EXISTING_TABLE = " to the existing table ";

    /** The tables, with their directives, framework-injected columns and sequences. */
    private final MigrationSchema schema;

    /** The committed lock, updated as tables are resolved. */
    private final MigrationLock lock;

    /** The changes no addition expresses, in the order they were found. */
    private final List<MigrationRefusal> refused = new ArrayList<>();

    /** Validates and records the columns the entities retire. */
    private final ColumnRetirement columnRetirement;

    /**
     * Creates the resolver.
     *
     * @param tables    the tables, with their directives, framework-injected columns and sequences.
     * @param committed the committed lock, updated as tables are resolved.
     */
    LockedMigration(final MigrationSchema tables, final MigrationLock committed) {

        this.schema = tables;
        this.lock = committed;
        this.columnRetirement = new ColumnRetirement(committed);
    }

    /**
     * Resolves a table's migration against the lock, recording what is new.
     *
     * @param  model the table.
     * @return       its creation and additions, with their versions.
     */
    LockedTable resolve(final SchemaModel model) {

        final String table = model.tableName();
        final String entityName = model.entityName();
        final int version = lock.versionOfTable(table);
        final TableShape mapped
            = TableShape.of(model, schema.specialColumnsFor(entityName), schema.sequencesFor(entityName));
        final Map<Integer, List<String>> recordedAlterations = lock.alterationsOf(table);

        if (lock.creation(table).isEmpty()) {

            lock.recordCreation(table, mapped.clauses());
        }
        final List<String> created = lock.creation(table);
        final List<String> recorded = new ArrayList<>(created);
        recordedAlterations.values().forEach(recorded::addAll);
        final ColumnRetirement.Resolution retirement
            = columnRetirement.resolve(entityName, table, schema.directiveFor(entityName), mapped, recorded);
        final TableShape current = mapped.withDropped(retirement.dropped());
        final TableShape.Difference difference = current.differenceFrom(recorded);
        final Map<Integer, TableShape> alterations = new TreeMap<>();
        recordedAlterations
            .forEach((alteration, clauses) -> alterations.put(alteration, current.restrictedTo(clauses)));
        final List<String> problems = refusalsOf(schema.ownerOf(entityName), table, current, difference);
        problems.addAll(retirement.problems());

        if (problems.isEmpty() && !difference.added().isEmpty()) {

            alterations.put(lock.record(MigrationLock.ALTER_PREFIX + table, difference.added()),
                current.restrictedTo(difference.added()));
        }
        problems.forEach(message -> refused.add(new MigrationRefusal(schema.ownerOf(entityName), message)));
        return new LockedTable(model, schema.directiveFor(entityName), version, current.restrictedTo(created),
            alterations, columnRetirement.recorded(table));
    }

    /**
     * The changes found so far that no addition expresses.
     *
     * @return the refusals, in the order they were found.
     */
    List<MigrationRefusal> refusals() {

        return Collections.unmodifiableList(refused);
    }

    /**
     * Refuses a change that concerns the lock rather than one entity.
     *
     * @param message the diagnostic.
     */
    void refuseOfLock(final String message) {

        refused.add(MigrationRefusal.ofLock(message));
    }

    /**
     * Refuses a change the lock cannot carry, reporting it on an entity.
     *
     * @param entity  the simple name of the entity the change concerns.
     * @param message the diagnostic.
     */
    void refuse(final String entity, final String message) {

        refused.add(new MigrationRefusal(entity, message));
    }

    /**
     * Refuses a table the lock records that no entity maps any more.
     *
     * @param table the table's name.
     */
    void refuseUnmapped(final String table) {

        refused.add(MigrationRefusal.ofLock("No entity maps table "
            + table
            + " any more, but "
            + lock.fileName()
            + " records it as already created. "
            + "Its data would stay in the database with nothing migrating it, and a renamed table would be "
            + "created empty beside it. Map the table again, or — if no database has applied its migrations "
            + "yet — delete the '"
            + MigrationLock.CREATE_PREFIX
            + table
            + "' and '"
            + MigrationLock.ALTER_PREFIX
            + table
            + "' lines from "
            + lock.fileName()
            + ". To drop it for real, remove the entity and list the "
            + "table in the '"
            + MigrationLock.RETIRED_OPTION
            + "' processor option; to rename it, write that migration by hand."));
    }

    private List<String> refusalsOf(
        final String entity, final String table, final TableShape current, final TableShape.Difference difference) {

        final List<String> messages = new ArrayList<>();

        for (final String removed: difference.removed()) {

            messages.add(ENTITY
                + entity
                + " no longer maps the "
                + TableShape.describe(removed)
                + OF_TABLE
                + table
                + ", which "
                + lock.fileName()
                + " records as already created. A generated migration only "
                + "adds to an existing table: it never drops, renames or redefines what a database may already "
                + "hold. Restore it as it was."
                + resetHint(table));
        }

        for (final Map.Entry<String, String> changed: difference.changed()) {

            messages.add(ENTITY
                + entity
                + " changes the "
                + TableShape.describe(changed.getKey())
                + OF_TABLE
                + table
                + " to '"
                + changed.getValue()
                + "', but "
                + lock.fileName()
                + " records it as already "
                + "created. A generated migration only adds to an existing table and cannot alter what a database "
                + "may already hold. Restore the previous definition and add a new field for the new one."
                + resetHint(table));
        }

        for (final String added: difference.added()) {

            final SchemaModel.@Nullable Column column = current.columnDefinedBy(added);

            if (TableShape.isPrimaryKey(added)) {

                messages.add(ENTITY
                    + entity
                    + ADDS_THE
                    + TableShape.describe(added)
                    + TO_EXISTING_TABLE
                    + table
                    + ". A table's primary key is part of its creation, which "
                    + "a database may already hold; a generated migration cannot change it."
                    + resetHint(table));
            } else if (TableShape.isRowConstraint(added)) {

                messages.add(ENTITY
                    + entity
                    + ADDS_THE
                    + TableShape.describe(added)
                    + TO_EXISTING_TABLE
                    + table
                    + ". Adding a unique constraint, unique index or check to a table that already holds rows "
                    + "fails when an existing row violates it, and the generated migration cannot know. Add it in "
                    + "a migration you write by hand after checking the data, or drop it from the entity. A plain "
                    + "index is added without this restriction."
                    + resetHint(table));
            } else if (column != null && !column.fillsExistingRows() && !DdlDefinitions.isComputed(column.sqlType())) {

                messages.add(ENTITY
                    + entity
                    + " adds the required "
                    + TableShape.describe(added)
                    + TO_EXISTING_TABLE
                    + table
                    + ". ALTER TABLE ... ADD COLUMN ... NOT NULL fails on a "
                    + "table that already holds rows, and the generated migration declares no column default to "
                    + "fill them. Make the new field nullable (mark it @Nullable, or make the relationship "
                    + "optional) so the column is added without NOT NULL."
                    + resetHint(table));
            }
        }
        return messages;
    }

    private String resetHint(final String table) {

        return " If no database has applied the migrations of table "
            + table
            + " yet, delete what follows '"
            + MigrationLock.CREATE_PREFIX
            + table
            + "' and every '"
            + MigrationLock.ALTER_PREFIX
            + table
            + "' line from "
            + lock.fileName()
            + ", then update the lock: the table's creation is recorded afresh.";
    }

    /**
     * A table's migration as the lock resolves it.
     *
     * @param  model       the table.
     * @param  directive   its migration directive.
     * @param  version     the version of its creation.
     * @param  creation    what its creation holds, exactly as recorded.
     * @param  alterations what each later script adds to it, by version.
     * @param  retirements the columns each later script drops from it, by version.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    record LockedTable(
        SchemaModel model, MigrationDirective directive, int version, TableShape creation,
        Map<Integer, TableShape> alterations, Map<Integer, List<ColumnRetirementSpec>> retirements) {

        /**
         * Creates the table with a version-ordered copy of its additions.
         *
         * @param model       the table.
         * @param directive   its migration directive.
         * @param version     the version of its creation.
         * @param creation    what its creation holds.
         * @param alterations what each later script adds to it.
         * @param retirements the columns each later script drops from it.
         */
        LockedTable {

            alterations = Collections.unmodifiableMap(new TreeMap<>(alterations));
            retirements = Collections.unmodifiableMap(new TreeMap<>(retirements));
        }
    }
}
