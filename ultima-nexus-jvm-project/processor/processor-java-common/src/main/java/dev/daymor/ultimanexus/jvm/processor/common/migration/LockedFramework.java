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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Gives the scripts the framework owns their versions in a migration lock, renders them, and refuses the two
 * changes a database that applied them cannot take: a script whose text changed, and a script the build no longer
 * selects.
 *
 * {@snippet :
 *
 * LockedFramework framework = new LockedFramework(lock, scripts);
 * framework.resolve();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LockedFramework {

    /** Opens a diagnostic about a script. */
    private static final String SCRIPT = "The framework's script ";

    /** The migration lock, updated as scripts are recorded. */
    private final MigrationLock lock;

    /** The scripts the build selected. */
    private final List<FrameworkScript> selected;

    /** Renders the Flyway files. */
    private final FlywaySqlEmitter flywayEmitter = new FlywaySqlEmitter();

    /** Renders the Liquibase changesets. */
    private final LiquibaseChangelogEmitter liquibaseEmitter = new LiquibaseChangelogEmitter();

    /** What the lock cannot carry. */
    private final List<MigrationRefusal> refused = new ArrayList<>();

    /** Each script by the version the lock gave it, once resolved. */
    private final Map<Integer, FrameworkScript> resolved = new TreeMap<>();

    /**
     * Creates the resolver.
     *
     * @param committed the migration lock, updated as scripts are recorded.
     * @param scripts   the scripts the build selected.
     */
    LockedFramework(final MigrationLock committed, final List<FrameworkScript> scripts) {

        this.lock = committed;
        this.selected = List.copyOf(scripts);
    }

    /**
     * Resolves the version of each script: the recorded one, or the next free one, recorded now with the checksum
     * of the script's text.
     */
    void resolve() {

        final Map<String, Integer> recorded = new HashMap<>();

        lock.scripts.forEach((version, script) -> {

            if (script.description().startsWith(MigrationLock.FRAMEWORK_PREFIX)) {

                recorded.put(nameOf(script), version);
            }
        });

        for (final FrameworkScript script: selected) {

            final Integer version = recorded.remove(script.name());

            if (version == null) {

                resolved.put(lock.record(MigrationLock.FRAMEWORK_PREFIX + script.name(), List.of(script.checksum())),
                    script);
            } else {

                refuseChanged(script, lock.scripts.get(version).heldText());
                resolved.put(version, script);
            }
        }
        recorded.keySet().forEach(this::refuseUnselected);
    }

    /**
     * Whether the build selected no script.
     *
     * @return {@code true} when there is nothing to write.
     */
    boolean isEmpty() {

        return selected.isEmpty();
    }

    /**
     * Adds the Flyway file of each resolved script.
     *
     * @param files receives each file's content by its resource path.
     */
    void addFlywayFiles(final Map<String, String> files) {

        resolved.forEach((version, script) -> files.put(
            MigrationWriter.FLYWAY_DIR + '/' + flywayEmitter.frameworkFileName(MigrationWriter.padded(version), script),
            script.sql()));
    }

    /**
     * The changeset of each resolved script, with the version that orders it among the others.
     *
     * @return each changeset by its version.
     */
    Map<Integer, LiquibaseChangelogEmitter.Changeset> changesets() {

        final Map<Integer, LiquibaseChangelogEmitter.Changeset> changesets = new TreeMap<>();
        resolved.forEach((version, script) -> changesets.put(version, liquibaseEmitter.frameworkChangeset(script)));
        return changesets;
    }

    /**
     * What the lock cannot carry: a script whose text changed, and a script no longer selected.
     *
     * @return the refusals, in the order they were found.
     */
    List<MigrationRefusal> refusals() {

        return List.copyOf(refused);
    }

    private static String nameOf(final LockScript script) {

        return script.description().substring(MigrationLock.FRAMEWORK_PREFIX.length());
    }

    // A database applied the script, so a changed text would never run there and the chain would claim a shape the
    // database does not have.
    private void refuseChanged(final FrameworkScript script, final String recorded) {

        if (!recorded.equals(script.checksum())) {

            refused.add(MigrationRefusal.ofLock(SCRIPT
                + script.name()
                + " now has the checksum "
                + script.checksum()
                + ", but "
                + lock.fileName()
                + " records "
                + recorded
                + " as already created. A generated migration cannot change a script a database may already have "
                + "applied; the framework adds a script of its own when a table changes."));
        }
    }

    private void refuseUnselected(final String name) {

        refused.add(MigrationRefusal.ofLock(SCRIPT
            + name
            + " is recorded in "
            + lock.fileName()
            + " as already created, but the build no longer selects it. Name its table again in the '"
            + FrameworkTables.OPTION
            + "' option or, if no database has applied it yet, delete its line."));
    }
}
