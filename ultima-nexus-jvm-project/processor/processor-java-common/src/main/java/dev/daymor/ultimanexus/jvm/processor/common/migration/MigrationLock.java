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

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.jspecify.annotations.Nullable;

/**
 * What earlier builds gave the generated migration scripts — each script's version and each table's shape —
 * so an applied script never changes: an existing script keeps its version and its content, and whatever is new
 * goes into a new script at the next free version.
 *
 * <p>
 * Flyway and Liquibase both refuse a database whose applied migrations moved or changed. A script renumbered
 * because a table was added before it in declaration order reads as a new migration that ran out of order; a
 * table's creation regenerated with a new column no longer matches the checksum the database recorded. The lock
 * records, per version, the script it was given to:
 * </p>
 * <ul>
 * <li>{@code create_} followed by the table's name, then the clauses the creation holds — its sequences, columns,
 * primary key, unique constraints, checks and indexes — separated by commas;</li>
 * <li>{@code alter_} followed by the table's name, then the clauses a later script added to it;</li>
 * <li>{@code add_foreign_keys}, then the referential constraints the script adds, each as its name and what it
 * enforces, separated by commas;</li>
 * <li>{@code drop_} followed by the table's name, then the statement dropping it: the retirement of a table whose
 * entity was removed, requested with the {@value #RETIRED_OPTION} processor option and recorded once so the drop
 * keeps its version.</li>
 * </ul>
 *
 * <p>
 * A build reads the committed lock, keeps every recorded version and renders each recorded table's creation with
 * exactly its recorded clauses; it gives each new table, each table's new clauses and each batch of new
 * constraints the next free version, and writes the updated lock as {@value #RESOURCE}, for the build to compare
 * with the committed one. A line that does not read — a version given twice, a line recording no clauses, an
 * unknown description — is refused with a message naming the file and the line, because guessing what a database
 * already applied would change a script it holds.
 * </p>
 *
 * {@snippet lang=text :
 *
 * 001 create_track id uuid not null, album_id uuid, PRIMARY KEY (id), INDEX idx_track_album_id (album_id)
 * 002 create_album id uuid not null, name varchar not null, PRIMARY KEY (id)
 * 003 add_foreign_keys fk_track_album_id FOREIGN KEY (album_id) REFERENCES album (id) ON DELETE CASCADE
 * 004 alter_track rating integer
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class MigrationLock {

    /** The processor option naming the committed lock file. */
    public static final String OPTION = "ultimanexus.migration.lock";

    /**
     * The processor option listing the tables to retire: comma-separated, each optionally schema-qualified. A
     * table listed here is dropped by a script of its own, once, and then no longer needs an entity.
     */
    public static final String RETIRED_OPTION = "ultimanexus.migration.retired";

    /** Where the updated lock is written in the class output. */
    public static final String RESOURCE = "META-INF/db/migration.lock";

    /** The description of a script adding foreign keys. */
    static final String FOREIGN_KEYS = "add_foreign_keys";

    /** The description of a script creating a table, followed by the table's name. */
    static final String CREATE_PREFIX = "create_";

    /** The description of a script adding to a table, followed by the table's name. */
    static final String ALTER_PREFIX = "alter_";

    /** The description of a script dropping a table, followed by the table's name. */
    static final String DROP_PREFIX = "drop_";

    /** Opens the description of a script the framework owns, followed by the script's name. */
    static final String FRAMEWORK_PREFIX = "framework_";

    /** Opens the description of a script dropping the columns an entity retired from a table. */
    static final String RETIRE_PREFIX = "retire_";

    /** The name a lock is referred to by when no file is named. */
    private static final String DEFAULT_NAME = "migrations.lock";

    /** Room for the lock's header and a few lines, grown as needed. */
    private static final int INITIAL_CAPACITY = 512;

    /** Separates a line's fields when the lock is written. */
    private static final String SEPARATOR = " ";

    /** Each recorded version's script, ordered by version. */
    final Map<Integer, LockScript> scripts;

    /** The tables the build asks to retire, by table name, with the name as the option wrote it. */
    final Map<String, String> retirementRequests;

    /** The file the lock was named as, or {@code null} when none was named. */
    private final @Nullable Path file;

    /** The version a batch of constraints unknown to the lock takes, once one is needed. */
    private @Nullable Integer newConstraintsVersion;

    private MigrationLock(
        final @Nullable Path lockFile, final Map<Integer, LockScript> recordedLockScripts,
        final @Nullable String retiredOption) {

        this.file = lockFile;
        this.scripts = recordedLockScripts;
        this.retirementRequests = LockDrops.requests(retiredOption);
    }

    /**
     * Reads the lock the processor options name.
     *
     * {@snippet :
     *
     * MigrationLock lock = MigrationLock.from(processingEnv.getOptions());
     * }
     *
     * @param  options the processor options.
     * @return         the lock; inactive when no lock file is named, empty when the named file does not exist yet.
     */
    public static MigrationLock from(final Map<String, String> options) {

        final String path = options.get(OPTION);

        if (path == null || path.isBlank()) {

            return new MigrationLock(null, new TreeMap<>(), options.get(RETIRED_OPTION));
        }
        final Path named = Path.of(path.trim());

        if (!Files.isRegularFile(named)) {

            return new MigrationLock(named, new TreeMap<>(), options.get(RETIRED_OPTION));
        }

        try {

            return new MigrationLock(named, LockReader.read(named, Files.readAllLines(named, StandardCharsets.UTF_8)),
                options.get(RETIRED_OPTION));
        } catch (final IOException unreadable) {

            throw new UncheckedIOException("The migration lock " + named + " cannot be read", unreadable);
        }
    }

    static MigrationLock parse(final List<String> lines) {

        final Path unnamed = Path.of(DEFAULT_NAME);

        return new MigrationLock(unnamed, LockReader.read(unnamed, lines), null);
    }

    /**
     * Whether a lock file was named, so versions come from it rather than from declaration order.
     *
     * @return {@code true} when versions are locked.
     */
    public boolean active() {

        return file != null;
    }

    /**
     * The lock file's name, for a diagnostic telling the reader which file to edit.
     *
     * @return the file name.
     */
    public String fileName() {

        if (file == null) {

            return DEFAULT_NAME;
        }
        return String.valueOf(file.getFileName());
    }

    /**
     * The version of the script creating a table: the recorded one, or the next free one, recorded now.
     *
     * @param  table the table's name.
     * @return       the version.
     */
    public int versionOfTable(final String table) {

        final String description = CREATE_PREFIX + table;

        for (final Map.Entry<Integer, LockScript> recorded: scripts.entrySet()) {

            if (recorded.getValue().description().equals(description)) {

                return recorded.getKey();
            }
        }
        final int next = nextFree();
        scripts.put(next, new LockScript(description, List.of()));

        return next;
    }

    /**
     * The clauses the creation of a table holds, as recorded.
     *
     * @param  table the table's name.
     * @return       the clauses; empty when the lock records the table without its shape, or not at all.
     */
    List<String> creation(final String table) {

        final Map.Entry<Integer, LockScript> created = createLine(table);

        if (created == null) {

            return List.of();
        }
        return created.getValue().held();
    }

    /**
     * Records the clauses the creation of a table holds, the table having been given its version already.
     *
     * @param table   the table's name.
     * @param clauses the clauses.
     */
    void recordCreation(final String table, final List<String> clauses) {

        final Map.Entry<Integer, LockScript> created = createLine(table);

        if (created != null) {

            scripts.put(created.getKey(), new LockScript(created.getValue().description(), clauses));
        }
    }

    /**
     * The scripts that added to a table after its creation, in version order.
     *
     * @param  table the table's name.
     * @return       each script's version and the clauses it added.
     */
    Map<Integer, List<String>> alterationsOf(final String table) {

        final String description = ALTER_PREFIX + table;
        final Map<Integer, List<String>> alterations = new TreeMap<>();

        for (final Map.Entry<Integer, LockScript> recorded: scripts.entrySet()) {

            if (recorded.getValue().description().equals(description)) {

                alterations.put(recorded.getKey(), recorded.getValue().held());
            }
        }
        return Collections.unmodifiableMap(alterations);
    }

    /**
     * Records a script at the next free version.
     *
     * @param  description the script's description, such as {@code alter_} or {@code drop_} and a table's name.
     * @param  clauses     what the script holds.
     * @return             the script's version.
     */
    int record(final String description, final List<String> clauses) {

        final int next = nextFree();
        scripts.put(next, new LockScript(description, clauses));

        return next;
    }

    /**
     * The definition the lock records for a foreign-key constraint.
     *
     * @param  constraint the constraint's name.
     * @return            the recorded definition, or {@code null} when the lock does not know the constraint.
     */
    @Nullable
    String constraintDefinition(final String constraint) {

        for (final LockScript recorded: scripts.values()) {

            if (FOREIGN_KEYS.equals(recorded.description())) {

                for (final String held: recorded.held()) {

                    if (LockClauses.firstWord(held).equals(constraint)) {

                        return held;
                    }
                }
            }
        }
        return null;
    }

    /**
     * The version of the script adding a foreign-key constraint: the recorded one, or — for every constraint
     * unknown to the lock — one new version shared by all of them, recorded now.
     *
     * @param  constraint the constraint's name.
     * @param  definition the constraint's name and what it enforces, as recorded.
     * @return            the version of the script adding it.
     */
    public int versionOfConstraint(final String constraint, final String definition) {

        for (final Map.Entry<Integer, LockScript> recorded: scripts.entrySet()) {

            if (FOREIGN_KEYS.equals(recorded.getValue().description())
                && recorded.getValue()
                    .held()
                    .stream()
                    .anyMatch(held -> LockClauses.firstWord(held).equals(constraint))) {

                return recorded.getKey();
            }
        }

        if (newConstraintsVersion == null) {

            newConstraintsVersion = nextFree();
            scripts.put(newConstraintsVersion, new LockScript(FOREIGN_KEYS, List.of()));
        }
        final LockScript batch = scripts.get(newConstraintsVersion);
        final List<String> held = new ArrayList<>(batch.held());
        held.add(definition);
        scripts.put(newConstraintsVersion, new LockScript(FOREIGN_KEYS, held));

        return newConstraintsVersion;
    }

    /**
     * The tables the lock records a script for.
     *
     * @return the table names, creations' and additions' alike.
     */
    Set<String> tables() {

        final Set<String> tables = new LinkedHashSet<>();

        for (final LockScript recorded: scripts.values()) {

            if (recorded.description().startsWith(CREATE_PREFIX)) {

                tables.add(recorded.description().substring(CREATE_PREFIX.length()));
            } else if (recorded.description().startsWith(ALTER_PREFIX)) {

                tables.add(recorded.description().substring(ALTER_PREFIX.length()));
            }
        }
        tables.removeAll(LockDrops.retired(scripts).keySet());

        return Collections.unmodifiableSet(tables);
    }

    /**
     * The lock as it stands, in the committed file's format.
     *
     * @return the lock's text, ordered by version.
     */
    public String render() {

        final StringBuilder text = new StringBuilder(INITIAL_CAPACITY)
            .append("# The version and content of each generated migration script. Commit this file: a build keeps\n"
                + "# every script recorded here unchanged and puts whatever is new in a script of its own.\n");

        for (final Map.Entry<Integer, LockScript> script: scripts.entrySet()) {

            text.append(String.format("%03d", script.getKey()))
                .append(SEPARATOR)
                .append(script.getValue().description());

            if (!script.getValue().held().isEmpty()) {

                text.append(SEPARATOR).append(script.getValue().heldText());
            }
            text.append('\n');
        }
        return text.toString();
    }

    private Map.@Nullable Entry<Integer, LockScript> createLine(final String table) {

        final String description = CREATE_PREFIX + table;

        for (final Map.Entry<Integer, LockScript> recorded: scripts.entrySet()) {

            if (recorded.getValue().description().equals(description)) {

                return recorded;
            }
        }
        return null;
    }

    private int nextFree() {

        if (scripts.isEmpty()) {

            return 1;
        }
        return new ArrayList<>(scripts.keySet()).getLast() + 1;
    }
}
