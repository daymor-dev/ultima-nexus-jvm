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

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Reads the lines of a migration lock, refusing any line it cannot read with a message naming the file and the
 * line, rather than guessing what a database already applied.
 *
 * {@snippet :
 *
 * Map<Integer, LockScript> scripts = LockReader.read(Path.of("migrations.lock"), Files.readAllLines(lockFile));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LockReader {

    /** A version: digits only, few enough to be an {@code int}. */
    private static final Pattern VERSION = Pattern.compile("\\d{1,9}");

    /** Any run of whitespace, which separates a line's fields. */
    private static final String WHITESPACE = "\\s+";

    /** The fields a line splits into: version, description, and what the script holds. */
    private static final int LINE_FIELDS = 3;

    /** Introduces a line number in a diagnostic. */
    private static final String LINE = " line ";

    private LockReader() {

        // Not instantiable
    }

    /**
     * Reads every script the lines record.
     *
     * @param  file                  the lock file the lines come from, named in a refusal.
     * @param  lines                 the lock's lines; blank lines and {@code #} comments are skipped.
     * @return                       each script by version, ordered by version.
     * @throws IllegalStateException when a line is not {@code <version> <description> <clauses>} or repeats a
     *                               version.
     */
    static Map<Integer, LockScript> read(final Path file, final List<String> lines) {

        final Map<Integer, LockScript> scripts = new TreeMap<>();
        final Map<Integer, Integer> lineOfVersion = new HashMap<>();

        for (int index = 0; index < lines.size(); index++) {

            final String trimmed = lines.get(index).strip();

            if (!trimmed.isEmpty() && !trimmed.startsWith("#")) {

                register(file, index + 1, trimmed, scripts, lineOfVersion);
            }
        }
        return scripts;
    }

    private static void register(
        final Path file, final int number, final String line, final Map<Integer, LockScript> scripts,
        final Map<Integer, Integer> lineOfVersion) {

        final String[] fields = line.split(WHITESPACE, LINE_FIELDS);

        if (fields.length != LINE_FIELDS || !VERSION.matcher(fields[0]).matches() || !isScript(fields[1])) {

            throw malformed(file, number, line);
        }
        final int version = Integer.parseInt(fields[0]);
        final Integer first = lineOfVersion.putIfAbsent(version, number);

        if (first != null) {

            throw repeated(file, number, fields[0], first);
        }
        scripts.put(version, new LockScript(fields[1], LockClauses.split(fields[2])));
    }

    private static boolean isScript(final String description) {

        return MigrationLock.FOREIGN_KEYS.equals(description)
            || description.length() > MigrationLock.DROP_PREFIX.length()
                && description.startsWith(MigrationLock.DROP_PREFIX)
            || description.length() > MigrationLock.FRAMEWORK_PREFIX.length()
                && description.startsWith(MigrationLock.FRAMEWORK_PREFIX)
            || description.length() > MigrationLock.RETIRE_PREFIX.length()
                && description.startsWith(MigrationLock.RETIRE_PREFIX)
            || description.length() > MigrationLock.CREATE_PREFIX.length()
                && description.startsWith(MigrationLock.CREATE_PREFIX)
            || description.length() > MigrationLock.ALTER_PREFIX.length()
                && description.startsWith(MigrationLock.ALTER_PREFIX);
    }

    private static IllegalStateException malformed(final Path file, final int number, final String line) {

        return new IllegalStateException(file.getFileName()
            + LINE
            + number
            + " is not '<version> <description> <clauses>' (for example '001 create_track id uuid not null, PRIMARY "
            + "KEY (id)'): '"
            + line
            + "'. A line that records no clauses was written by an older build and cannot be read. If no database "
            + "has applied these migrations yet, delete the lock file and run updateMigrationLock to record it "
            + "afresh; otherwise write the line out as the clauses of the script the database applied.");
    }

    private static
        IllegalStateException repeated(final Path file, final int number, final String version, final int first) {

        return new IllegalStateException(file.getFileName()
            + LINE
            + number
            + " repeats version "
            + version
            + ", which line "
            + first
            + " already holds. Two branches that each took the next free version produce this when merged: give "
            + "the script no database has applied the next free version.");
    }
}
