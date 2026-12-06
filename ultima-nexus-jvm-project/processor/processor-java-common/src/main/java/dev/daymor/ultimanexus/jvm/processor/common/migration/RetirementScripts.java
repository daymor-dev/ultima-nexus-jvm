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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders the scripts that drop the columns a table has retired, one per recorded retirement.
 *
 * {@snippet :
 *
 * Map<String, String> files = RetirementScripts.flyway(new FlywaySqlEmitter(), table);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RetirementScripts {

    private RetirementScripts() {

        // Not instantiable
    }

    /**
     * The Flyway scripts retiring a table's columns.
     *
     * @param  emitter the Flyway emitter.
     * @param  table   the table, as the lock resolves it.
     * @return         each script's file name and body.
     */
    static Map<String, String> flyway(final FlywaySqlEmitter emitter, final LockedMigration.LockedTable table) {

        final String name = table.model().tableName();
        final Map<String, String> scripts = new LinkedHashMap<>();
        table.retirements()
            .forEach(
                (version, columns) -> scripts.put(emitter.retirementFileName(MigrationWriter.padded(version), name),
                    emitter.retirementBody(name, table.directive(), columns)));
        return scripts;
    }

    /**
     * The Liquibase changesets retiring a table's columns, each with its version.
     *
     * @param  emitter the Liquibase emitter.
     * @param  table   the table, as the lock resolves it.
     * @return         the versioned changesets.
     */
    static List<Map.Entry<Integer, LiquibaseChangelogEmitter.Changeset>> liquibase(
        final LiquibaseChangelogEmitter emitter, final LockedMigration.LockedTable table) {

        final String name = table.model().tableName();
        return table.retirements()
            .entrySet()
            .stream()
            .map(retirement -> Map.entry(retirement.getKey(),
                emitter.retirementChangeset(MigrationWriter.padded(retirement.getKey()), name, table.directive(),
                    retirement.getValue())))
            .toList();
    }
}
