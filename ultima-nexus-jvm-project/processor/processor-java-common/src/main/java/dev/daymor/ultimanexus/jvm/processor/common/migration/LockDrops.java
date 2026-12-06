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

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

/**
 * What a migration lock and the retired-tables option say about dropped tables.
 *
 * {@snippet :
 *
 * Map<String, String> requests = LockDrops.requests("track_embedding, billing.legacy");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LockDrops {

    private LockDrops() {

        // Not instantiable
    }

    /**
     * Reads the retired-tables option.
     *
     * @param  option the option's value, comma-separated table names, each optionally schema-qualified.
     * @return        each table's name by name without schema, with the name as written.
     */
    static Map<String, String> requests(final @Nullable String option) {

        final Map<String, String> requests = new TreeMap<>();

        if (option != null) {

            for (final String entry: option.split(",")) {

                final String name = entry.strip();

                if (!name.isEmpty()) {

                    requests.put(name.substring(name.lastIndexOf('.') + 1), name);
                }
            }
        }
        return Collections.unmodifiableMap(requests);
    }

    /**
     * The tables the lock records as dropped.
     *
     * @param  scripts the lock's scripts.
     * @return         each table's name with the version of its drop script.
     */
    static Map<String, Integer> retired(final Map<Integer, LockScript> scripts) {

        final Map<String, Integer> retired = new TreeMap<>();

        for (final Map.Entry<Integer, LockScript> recorded: scripts.entrySet()) {

            if (recorded.getValue().description().startsWith(MigrationLock.DROP_PREFIX)) {

                retired.put(recorded.getValue().description().substring(MigrationLock.DROP_PREFIX.length()),
                    recorded.getKey());
            }
        }
        return Collections.unmodifiableMap(retired);
    }

    /**
     * The first recorded foreign key a table owns or is referenced by.
     *
     * @param  scripts the lock's scripts.
     * @param  table   the table's name.
     * @return         the constraint's definition, or {@code null} when there is none.
     */
    static @Nullable String foreignKeyTouching(final Map<Integer, LockScript> scripts, final String table) {

        for (final LockScript recorded: scripts.values()) {

            if (MigrationLock.FOREIGN_KEYS.equals(recorded.description())) {

                for (final String held: recorded.held()) {

                    if (held.contains(" REFERENCES " + table + " (") || held.startsWith("fk_" + table + '_')) {

                        return held;
                    }
                }
            }
        }
        return null;
    }
}
