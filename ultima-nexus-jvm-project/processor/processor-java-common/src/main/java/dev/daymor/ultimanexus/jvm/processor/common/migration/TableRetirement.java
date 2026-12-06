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

import java.util.List;
import java.util.Map;

/**
 * Applies the retirements a build asks for: a table listed in the {@value MigrationLock#RETIRED_OPTION} option
 * that no entity maps is dropped once, the drop being recorded in the lock; every request that would hide an
 * accidental removal is refused instead.
 *
 * {@snippet :
 *
 * new TableRetirement(lock, resolver).apply(Map.of("companys", "Company"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TableRetirement {

    /** Opens a diagnostic naming a table. */
    private static final String TABLE = "Table ";

    /** Follows the table in a diagnostic about the option. */
    private static final String LISTED_IN = " is listed in " + MigrationLock.RETIRED_OPTION;

    /** The committed lock, updated as drops are recorded. */
    private final MigrationLock lock;

    /** Collects the refusals. */
    private final LockedMigration resolver;

    /**
     * Creates the retirement.
     *
     * @param committed the committed lock.
     * @param refusals  where a refused request is reported.
     */
    TableRetirement(final MigrationLock committed, final LockedMigration refusals) {

        this.lock = committed;
        this.resolver = refusals;
    }

    /**
     * Records the requested drops and refuses what cannot be retired.
     *
     * @param mapped the entity name of each table an entity maps, by table name.
     */
    void apply(final Map<String, String> mapped) {

        final Map<String, Integer> retired = LockDrops.retired(lock.scripts);

        mapped.forEach((table, entity) -> {

            if (retired.containsKey(table)) {

                resolver.refuse(entity,
                    "Entity "
                        + entity
                        + " maps table "
                        + table
                        + ", which "
                        + lock.fileName()
                        + " records as dropped by version "
                        + MigrationWriter.padded(retired.get(table))
                        + ". A dropped table cannot come back under the same name: map the entity to another table.");
            }
        });

        lock.retirementRequests.forEach((table, requested) -> {

            if (mapped.containsKey(table)) {

                resolver.refuse(mapped.get(table),
                    TABLE
                        + table
                        + LISTED_IN
                        + " but entity "
                        + mapped.get(table)
                        + " still maps it. Remove the entity first, or take the table out of the option.");
            } else if (!retired.containsKey(table)) {

                retire(table, requested);
            }
        });
    }

    private void retire(final String table, final String requested) {

        final String foreignKey = LockDrops.foreignKeyTouching(lock.scripts, table);

        if (lock.tables().contains(table) && foreignKey == null) {

            lock.record(MigrationLock.DROP_PREFIX + table, List.of("DROP TABLE IF EXISTS " + requested + " CASCADE"));
        } else if (foreignKey == null) {

            resolver.refuseOfLock(TABLE
                + table
                + LISTED_IN
                + " but "
                + lock.fileName()
                + " records no migration for it. Check the table's name against the lock.");
        } else {

            resolver.refuseOfLock(TABLE
                + table
                + " cannot be retired: "
                + lock.fileName()
                + " records the foreign key '"
                + foreignKey
                + "' on it, and the script that added that key would change once the table is gone. "
                + "Drop the table with a migration written by hand.");
        }
    }
}
